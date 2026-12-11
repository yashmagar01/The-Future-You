import { useState, useEffect, useRef } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Card } from "@/components/ui/card";
import { AlertCircle,  Loader2, 
  Upload, 
  FileVideo, 
  Zap, 
  Shield, 
  Clock,
  Settings,
  Info 
} from 'lucide-react';
import Layout from "@/components/Layout";
import { Button } from "@/components/ui/button";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { VideoRecorder } from "@/components/VideoRecorder";
import { DebugOnboardingReset } from "@/components/DebugOnboardingReset";

import { useAuth } from "@/contexts/AuthContext";
import { useToast } from "@/hooks/use-toast";
import { Progress } from "@/components/ui/progress";
import { supabase, supabaseUrl } from "@/integrations/supabase/client";
import { useCreateRecording } from "@/hooks/useRecordings";
import { getLevelById, getTaskDurationSec, formatTaskDuration } from "@/data/playLevels";
import { usePlay } from "@/contexts/PlayContext";
import { ProcessingTips } from "@/components/ProcessingTips";

import { cn } from "@/lib/utils";

const Record = () => {

  const [isUploading, setIsUploading] = useState(false);
  // ... (rest of state items are unchanged, just showing context)

  const [uploadProgress, setUploadProgress] = useState(0);
  const [processingProgress, setProcessingProgress] = useState(0);
  const [statusMessage, setStatusMessage] = useState("");
  const [userRole, setUserRole] = useState<'tester' | 'user' | 'admin'>('user');
  const [loadingRole, setLoadingRole] = useState(true);
  const { mutateAsync: createRecording } = useCreateRecording();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const levelIdFromParams = searchParams.get('level');
  const activeLevel = levelIdFromParams ? getLevelById(levelIdFromParams) : undefined;
  const taskDurationSec = activeLevel ? getTaskDurationSec(activeLevel) : null;
  const { isUnlocked } = usePlay();
  const { toast } = useToast();

  // Direct links can't skip the quest ladder.
  useEffect(() => {
    if (activeLevel && !isUnlocked(activeLevel.level)) {
      toast({
        title: 'Level Locked 🔒',
        description: `Clear Level ${activeLevel.level - 1} to unlock "${activeLevel.title}".`,
        variant: 'destructive',
      });
      navigate('/play', { replace: true });
    }
  }, [activeLevel, isUnlocked, navigate, toast]);

  // Fetch user role from profiles table
  useEffect(() => {
    const fetchUserRole = async () => {
      if (!user) {
        setLoadingRole(false);
        return;
      }

      try {
        const { data, error } = await supabase
          .from('profiles')
          .select('role')
          .eq('id', user.id)
          .maybeSingle();

        if (error) {
          console.error('Error fetching user role:', error);
        } else if (data) {
          setUserRole(data.role as 'tester' | 'user' | 'admin');
        }
      } catch (error) {
        console.error('Error:', error);
      } finally {
        setLoadingRole(false);
      }
    };

    fetchUserRole();
  }, [user]);

  const pollIntervalRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const pollTimeoutRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    return () => {
      if (pollIntervalRef.current) clearInterval(pollIntervalRef.current);
      if (pollTimeoutRef.current) clearTimeout(pollTimeoutRef.current);
    };
  }, []);

  // Poll the real processing status. The backend gives us three states, not a
  // percentage, so the UI shows an indeterminate bar instead of a fake number.
  const pollForStatus = (recordingId: string) => {
    if (pollIntervalRef.current) clearInterval(pollIntervalRef.current);
    if (pollTimeoutRef.current) clearTimeout(pollTimeoutRef.current);

    const interval = setInterval(async () => {
      try {
        const { data, error } = await supabase
          .from('recordings')
          .select('status')
          .eq('id', recordingId)
          .single();

        if (error) {
          console.error('Error polling status:', error);
          return;
        }

        if (data.status === 'processing') {
          setStatusMessage("Analysis in progress.");
        } else if (data.status === 'completed') {
          setStatusMessage("Analysis complete.");
          setProcessingProgress(100);
          clearInterval(interval);
          if (pollTimeoutRef.current) clearTimeout(pollTimeoutRef.current);
          setTimeout(() => {
            navigate(`/analysis/${recordingId}`);
          }, 1000);
        } else if (data.status === 'failed') {
          setStatusMessage("Analysis failed.");
          clearInterval(interval);
          if (pollTimeoutRef.current) clearTimeout(pollTimeoutRef.current);
          toast({
            title: "Processing Failed",
            description: "The AI could not analyze your video. Please try again.",
            variant: "destructive",
          });
          setIsUploading(false);
        }
      } catch (err) {
        console.error("Polling error:", err);
      }
    }, 2000); // Poll every 2 seconds

    pollIntervalRef.current = interval;

    // Safety timeout: Stop polling after 5 minutes without trapping the UI in a spinner
    pollTimeoutRef.current = setTimeout(() => {
      clearInterval(interval);
      setIsUploading(false);
      setStatusMessage("Processing is taking longer than expected. Check Gallery shortly.");
      toast({
        title: "Still Processing",
        description: "Your video is queued on the processor. Visit Gallery in a moment to view results.",
      });
    }, 300000);
  };

  const uploadFileWithProgress = async (file: File, path: string) => {
    // Get fresh session first
    const { data: { session }, error } = await supabase.auth.getSession();
    let token = session?.access_token;

    if (error || !token) {
      const { data: { session: newSession }, error: refreshError } = await supabase.auth.refreshSession();
      if (refreshError || !newSession?.access_token) {
        throw new Error('Session expired. Please log in again.');
      }
      token = newSession.access_token;
    }

    return new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      const url = `${supabaseUrl}/storage/v1/object/recordings/${path}`;
      
      xhr.open('POST', url);
      
      xhr.setRequestHeader('Authorization', `Bearer ${token}`);
      xhr.setRequestHeader('Content-Type', file.type);
      // xhr.setRequestHeader('x-client-info', 'supabase-js-web');
      
      xhr.upload.onprogress = (event) => {
        if (event.lengthComputable) {
          const percent = Math.round((event.loaded / event.total) * 100);
          setUploadProgress(percent);
        }
      };
      
      xhr.onload = () => {
        if (xhr.status >= 200 && xhr.status < 300) {
          resolve(xhr.response);
        } else {
          console.error('Upload failed response:', xhr.responseText);
          reject(new Error(`Upload failed with status ${xhr.status}: ${xhr.responseText}`));
        }
      };
      
      xhr.onerror = () => reject(new Error('Network error during upload'));
      
      xhr.send(file);
    });
  };

  const handleRecordingComplete = async (blob: Blob, duration: number) => {
    if (!user) return;

    try {
      setIsUploading(true);
      setUploadProgress(0);
      setProcessingProgress(0);
      setStatusMessage("Starting upload...");

      toast({
        title: "Uploading...",
        description: "Please wait while we upload your video.",
      });

      // 1. Upload Video to Supabase Storage
      const fileName = `${user.id}/${Date.now()}.webm`;
      const file = new File([blob], fileName, { type: 'video/webm' });

      console.log('Uploading recording to Supabase Storage:', fileName);
      
      await uploadFileWithProgress(file, fileName);

      console.log('Upload successful, creating database record...');
      setStatusMessage("Finalizing upload...");

      // Ensure the Supabase JS client has a fresh JWT before the DB insert
      await supabase.auth.getSession();

      // 2. Use Hook to Insert Metadata
      const recordingData = await createRecording({
        video_url: fileName,
        duration_seconds: duration,
        file_size_bytes: blob.size,
        status: 'uploaded', // Set to 'uploaded' for the backend worker
        title: activeLevel
          ? `Level ${activeLevel.level}: ${activeLevel.task?.title || activeLevel.title}`
          : `Recording ${new Date().toLocaleDateString()}`,
        metadata: {
          level_id: activeLevel?.id ?? null,
          level_number: activeLevel?.level ?? null,
        },
      });

      console.log('Database record created:', recordingData.id);
      setStatusMessage("Waiting for AI processor...");

      // 3. Start Polling for Status
      pollForStatus(recordingData.id);

    } catch (error) {
          console.error('Upload failed:', error);
          const errorMessage = error instanceof Error
            ? error.message
            : (error as { message?: string; error_description?: string } | unknown)?.message || (error as { message?: string; error_description?: string } | unknown)?.error_description || JSON.stringify(error) || 'Unknown error occurred';
      toast({
        title: "Upload Failed",
        description: errorMessage,
        variant: "destructive",
      });
      setIsUploading(false);
    }
  };

  const handleFileUpload = async (file: File) => {
    if (!user) return;

    try {
      setIsUploading(true);
      setUploadProgress(0);
      setProcessingProgress(0);
      setStatusMessage("Starting upload...");

      toast({
        title: "Uploading...",
        description: "Please wait while we upload your video.",
      });

      // Get video duration with timeout
      const video = document.createElement('video');
      video.preload = 'metadata';

      const duration = await Promise.race([
        new Promise<number>((resolve, reject) => {
          video.onloadedmetadata = () => {
            if (isNaN(video.duration) || video.duration === 0) {
              reject(new Error('Invalid video duration'));
            } else {
              resolve(Math.floor(video.duration));
            }
          };
          video.onerror = () => reject(new Error('Failed to load video metadata'));
          video.src = URL.createObjectURL(file);
        }),
        new Promise<number>((_, reject) =>
          setTimeout(() => reject(new Error('Timeout loading video metadata')), 10000)
        )
      ]).finally(() => {
        URL.revokeObjectURL(video.src);
      });

      console.log('Video duration:', duration, 'seconds');

      // Validate file size (Supabase free tier limit is 50MB)
      const MAX_FILE_SIZE = 50 * 1024 * 1024; // 50MB in bytes
      const fileSizeMB = (file.size / (1024 * 1024)).toFixed(2);
      
      if (file.size > MAX_FILE_SIZE) {
        throw new Error(
          `Video file is too large (${fileSizeMB} MB). Maximum allowed size is 50 MB. ` +
          `Please compress your video or record a shorter clip.`
        );
      }
      
      console.log(`File size: ${fileSizeMB} MB (within 50 MB limit)`);

      // 1. Upload Video to Supabase Storage
      const sanitizedFileName = file.name.replace(/[^a-zA-Z0-9.-]/g, '_');
      const fileName = `${user.id}/${Date.now()}-${sanitizedFileName}`;
      
      console.log('Uploading to Supabase Storage:', fileName);
      
      await uploadFileWithProgress(file, fileName);

      console.log('Upload successful, creating database record...');
      setStatusMessage("Finalizing upload...");

      // Ensure the Supabase JS client has a fresh JWT before the DB insert
      await supabase.auth.getSession();

      // 2. Use Hook to Insert Metadata
      const recordingData = await createRecording({
        video_url: fileName,
        duration_seconds: duration,
        file_size_bytes: file.size,
        status: 'uploaded',
        title: activeLevel
          ? `Level ${activeLevel.level}: ${activeLevel.task?.title || activeLevel.title}`
          : file.name || `Uploaded ${new Date().toLocaleDateString()}`,
        metadata: {
          level_id: activeLevel?.id ?? null,
          level_number: activeLevel?.level ?? null,
        },
      });

      console.log('Database record created:', recordingData.id);
      setStatusMessage("Waiting for AI processor...");

      // 3. Start Polling for Status
      pollForStatus(recordingData.id);

    } catch (error) {
          console.error('Upload error:', error);
          const errorMessage = error instanceof Error
            ? error.message
            : (error as { message?: string; error_description?: string } | unknown)?.message || (error as { message?: string; error_description?: string } | unknown)?.error_description || JSON.stringify(error) || 'Unknown error occurred';
      toast({
        title: "Upload Failed",
        description: errorMessage,
        variant: "destructive",
      });
      setIsUploading(false);
    }
  };

  return (
    <Layout>
      <div className="container mx-auto px-4 py-8 sm:py-12 max-w-4xl">
        <div className="text-center mb-6 sm:mb-8 animate-fade-in">
          <h1 className="text-3xl sm:text-4xl font-bold mb-3 px-2">
            {isUploading ? "Processing Session" : "Record Your Reflection"}
          </h1>
          {!isUploading && (
            <p className="text-muted-foreground text-base sm:text-lg px-2">
              Take 5-10 minutes to practice your communication skills
            </p>
          )}
        </div>

        {/* Preparation Content - Only show when NOT uploading */}
        {!isUploading && (
          <>
            {/* Role-based banner */}
            {!loadingRole && (
              <Alert className="mb-4 border-border sm:mb-6">
                <Clock className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
                <AlertDescription className="text-sm">
                  <strong>Processing time:</strong>{" "}
                  {userRole === 'tester' || userRole === 'admin'
                    ? "your account is on the priority queue, so analysis usually starts within a minute."
                    : "analysis usually starts within a few minutes."}{" "}
                  You can leave this page; processing continues in the background.
                </AlertDescription>
              </Alert>
            )}

            <Alert className="mb-6 border-border sm:mb-8">
              <Shield className="h-4 w-4 text-brand-green" aria-hidden="true" />
              <AlertDescription className="text-sm">
                <strong>Where the video goes:</strong> it is stored in your private account bucket
                and sent to the analysis service. There is no public feed and no sharing.
              </AlertDescription>
            </Alert>
          </>
        )}

        {/* Play Mode Level Banner */}
        {!isUploading && activeLevel && (
          <div className="mb-6 rounded-lg border border-border bg-card p-5 md:p-6">
            <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
              <div className="flex items-start gap-4">
                <div className="w-14 h-14 rounded-md bg-primary/10 border border-primary/20 flex items-center justify-center text-3xl flex-shrink-0">
                  {activeLevel.emoji}
                </div>
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-xs font-semibold px-2.5 py-0.5 rounded-md bg-primary text-primary-foreground uppercase tracking-wider">
                      Level {activeLevel.level}
                    </span>
                    <span className="text-xs font-semibold px-2 py-0.5 rounded-md bg-muted text-muted-foreground">
                      Target ~{activeLevel.durationTargetSec}s
                    </span>
                    <span className="text-xs font-semibold px-2 py-0.5 rounded-md bg-muted text-muted-foreground">
                      Pass at {activeLevel.unlockAfterScore}+
                    </span>
                    <span className="text-xs font-semibold px-2 py-0.5 rounded-md bg-primary/10 text-primary">
                      +{activeLevel.xpReward} XP
                    </span>
                  </div>
                  <h2 className="font-semibold text-xl text-foreground">
                    {activeLevel.title}{" "}
                    <span className="font-normal text-muted-foreground text-sm">{activeLevel.tagline}</span>
                  </h2>
                  <p className="text-sm text-foreground/90 leading-relaxed pt-1">
                    "{activeLevel.prompt}"
                  </p>
                  {activeLevel.task && (
                    <div className="mt-3 rounded-2xl border border-amber-500/30 bg-amber-500/5 p-4">
                      <div className="flex items-center gap-2">
                        <span className="text-lg" aria-hidden="true">🤖</span>
                        <p className="text-sm font-bold text-amber-700">
                          Bot Task: {activeLevel.task.title}
                        </p>
                      </div>
                      <p className="text-sm text-foreground/90 mt-1.5 leading-relaxed">
                        "{activeLevel.task.instruction}"
                      </p>
                      <p className="text-xs font-semibold text-amber-600 mt-1.5">
                        Task type: {activeLevel.task.type.replace(/_/g, ' ')} · Duration: ~{formatTaskDuration(activeLevel.task.durationSec)} · Complete via video recording or upload
                      </p>
                    </div>
                  )}
                  <div className="flex flex-wrap items-center gap-1.5 pt-1">
                    <span className="text-xs font-semibold text-muted-foreground mr-1">Focus areas:</span>
                    {activeLevel.focusMetrics.map((m) => (
                      <span key={m} className="text-[11px] font-semibold px-2 py-0.5 rounded-md bg-secondary text-secondary-foreground capitalize">
                        {m}
                      </span>
                    ))}
                  </div>
                </div>
              </div>

              <div className="flex-shrink-0 self-start md:self-center">
                <Button variant="outline" size="sm" onClick={() => navigate('/play')} className="text-xs">
                  Change level
                </Button>
                {activeLevel?.task && (
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => navigate(`/companion?task=${activeLevel.id}`)}
                    className="text-xs ml-2"
                  >
                    🤖 Ask Bot for Task
                  </Button>
                )}
              </div>
            </div>
          </div>
        )}

        {isUploading ? (
          <div>
            <Card className="flex min-h-[400px] flex-col items-center justify-center p-6 sm:p-12">
              <div className="w-full max-w-xl space-y-10 text-center">
                {/* STATE A: Uploading (real byte progress) */}
                {uploadProgress < 100 ? (
                  <div className="space-y-8">
                    <div className="relative mb-6">
                      <div className="absolute inset-0 flex items-center justify-center">
                        <span className="text-xl font-semibold tabular-nums text-foreground/80">{uploadProgress}%</span>
                      </div>
                      <Loader2 className="mx-auto h-24 w-24 animate-spin text-primary/20" aria-hidden="true" />
                    </div>
                    <div>
                      <h3 className="text-2xl font-semibold mb-2">Uploading your video</h3>
                      <p className="text-muted-foreground">The percentage above is the real upload progress.</p>
                    </div>
                    <Progress value={uploadProgress} className="w-full h-3" />
                  </div>
                ) : (
                  /* STATE B: Queued or processing. The backend reports state, not a percentage. */
                  <div className="space-y-8">
                    <div className="space-y-4">
                      <div className="mx-auto mb-6 flex h-20 w-20 items-center justify-center rounded-full bg-primary/10">
                        <Zap className="h-10 w-10 text-primary" aria-hidden="true" />
                      </div>

                      <h3 className="text-xl font-semibold sm:text-3xl">
                        {statusMessage || "Waiting for the analysis service"}
                      </h3>

                      <p className="text-base text-muted-foreground sm:text-lg">
                        The analysis runs in the background. You will be taken to the report when it finishes.
                      </p>
                    </div>

                    <div className="h-3 w-full overflow-hidden rounded-full bg-muted" role="status" aria-label="Analysis in progress">
                      <div className="h-full w-1/3 animate-pulse rounded-full bg-primary" />
                    </div>

                    <ProcessingTips />

                    <div className="flex items-center justify-center gap-2 border-t border-border pt-6 text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                      <Shield className="h-3 w-3" aria-hidden="true" />
                      <span>Private · Encrypted · No public feed</span>
                    </div>
                  </div>
                )}
              </div>
            </Card>
          </div>
        ) : (
          <VideoRecorder
            onRecordingComplete={handleRecordingComplete}
            onUploadFile={handleFileUpload}
            maxDuration={taskDurationSec ?? (activeLevel ? Math.max(activeLevel.durationTargetSec * 2, 60) : 600)}
            targetDuration={taskDurationSec ?? activeLevel?.durationTargetSec}
            task={activeLevel?.task}
          />
        )}
      </div>
      <DebugOnboardingReset />
    </Layout>
  );
};

export default Record;
