import { useState, useRef, useMemo, useCallback, useEffect } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { extractStoragePath, useRecording } from '@/hooks/useRecordings';
import { supabase } from '@/integrations/supabase/client';
import Layout from '@/components/Layout';
import ExportButton from '@/components/ExportButton';
import AnalysisResults, { AnalysisData, AnalysisMetrics } from '@/components/AnalysisResults';
import TranscriptViewer from '@/components/TranscriptViewer';
import { LevelCompleteModal } from '@/components/play/LevelCompleteModal';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';
import { ArrowLeft, Upload, AlertCircle } from 'lucide-react';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { usePlay } from '@/contexts/PlayContext';
import { PLAY_LEVELS } from '@/data/playLevels';
import { api } from '@/lib/api';
import { useToast } from '@/hooks/use-toast';



const Analysis = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { data: recording, isLoading, error } = useRecording(id || '');
  const { recordLevelResult, awardReflectionXp, lastResult, clearLastResult, isUnlocked } = usePlay();
  const { toast } = useToast();
  const [showComplete, setShowComplete] = useState(false);
  const handledKeyRef = useRef<string | null>(null);
  const [currentTime, setCurrentTime] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);
  const [signedVideoUrl, setSignedVideoUrl] = useState<string | null>(null);
  const [videoUrlError, setVideoUrlError] = useState<string | null>(null);

  const videoRef = useRef<HTMLVideoElement>(null);

  useEffect(() => {
    let active = true;
    const rawUrl = recording?.video_url;
    if (!rawUrl || recording?.source_deleted_at) {
      setSignedVideoUrl(null);
      setVideoUrlError(null);
      return;
    }

    const storagePath = extractStoragePath(rawUrl);
    if (!storagePath) {
      setSignedVideoUrl(rawUrl.startsWith('http') ? rawUrl : null);
      setVideoUrlError(null);
      return;
    }

    supabase.storage
      .from('recordings')
      .createSignedUrl(storagePath, 3600)
      .then(({ data, error: signErr }) => {
        if (!active) return;
        if (signErr || !data?.signedUrl) {
          setSignedVideoUrl(null);
          setVideoUrlError(signErr?.message || 'Unable to authorize video playback');
        } else {
          setSignedVideoUrl(data.signedUrl);
          setVideoUrlError(null);
        }
      });

    return () => {
      active = false;
    };
  }, [recording?.video_url, recording?.source_deleted_at]);

  // Determine back navigation context
  const referrer = document.referrer;
  const backText = referrer.includes('/gallery') 
    ? 'Back to Gallery' 
    : referrer.includes('/record') 
    ? 'Upload Another' 
    : 'Back to Dashboard';
  
  const backPath = referrer.includes('/gallery') 
    ? '/gallery' 
    : referrer.includes('/record') 
    ? '/record' 
    : '/dashboard';


  // Transform feedback data to AnalysisData format
  // ponytail: memo so video timeupdate (every frame) doesn't rebuild objects/regex
  const analysisData: AnalysisData | null = useMemo(() => {
    const fb = recording?.feedback;
    if (!fb) return null;
    const rawInsights = (fb.key_insights ?? {}) as AnalysisMetrics & {
      transcript?: string;
      word_timestamps?: { word: string; start: number; end: number }[];
    };
    const mergedMetrics: AnalysisMetrics = {
      ...rawInsights,
      structure_score: fb.structure_score ?? rawInsights.structure_score ?? rawInsights.sentiment?.structure_score ?? undefined,
    };

    return {
      overall_score: fb.overall_score ?? 0,
      metrics: mergedMetrics,
      advanced_metrics: (fb.advanced_metrics ?? undefined) as AnalysisData['advanced_metrics'],
      strengths: fb.strengths ?? undefined,
      improvements: fb.improvements ?? undefined,
      transcript_summary: rawInsights.transcript || "No transcript available.",
      video_id: recording.id,
      created_at: recording.created_at || undefined,
    };
  }, [recording]);

  // Play Mode level context (attached when recording started from a play level)
  const levelId = useMemo(() => {
    const meta = (recording?.metadata ?? null) as { level_id?: string | null; level_number?: number | null } | null;
    return typeof meta?.level_id === 'string' ? meta.level_id : null;
  }, [recording]);
  // When a play session recording gets analyzed, submit the score and open the completion modal
  useEffect(() => {
    if (!analysisData) return;
    const score = analysisData.overall_score;
    if (score == null) return;
    const key = `${recording?.id}-${score}`;
    if (handledKeyRef.current === key) return;
    handledKeyRef.current = key;

    if (levelId) {
      // The recording id makes this idempotent across refreshes/re-renders.
      const result = recordLevelResult(levelId, score, recording?.id);
      if (!result.alreadyClaimed) {
        setShowComplete(true);
      }

      // Persist the cleared level score to the community leaderboard (best score per user+level).
      if (!result.alreadyClaimed) {
        const scoreSessionId = recording?.id ?? `analysis-${levelId}-${Math.round(score)}`;
        void (async () => {
          try {
            const { data: sessionData } = await supabase.auth.getSession();
            const userId = sessionData?.session?.user?.id;
            if (userId) {
              await api.savePlayScore({
                userId,
                levelId,
                score,
                stars: result.stars,
                xp: result.xpEarned,
                sessionId: scoreSessionId,
              });
            }
          } catch {
            // Leaderboard persistence is best-effort — never block the XP flow on it.
          }
        })();
      }
    } else {
      const { xpEarned, newBadge } = awardReflectionXp(score, recording?.id);
      if (xpEarned > 0) {
        toast({
          title: 'Reflection Analyzed! ⚡',
          description: `+${xpEarned} XP added to your Speaker Rank!${newBadge ? ` 🏆 Unlocked badge: ${newBadge}` : ''}`,
        });
      }
    }
  }, [analysisData, levelId, recording?.id, recordLevelResult, awardReflectionXp, toast]);

  // Build transcript using real word timestamps when stored, falling back to proportional sentence timing
  const displayTranscript: { time: number; text: string }[] = useMemo(() => {
    const insights = (recording?.feedback?.key_insights ?? {}) as {
      transcript?: string;
      word_timestamps?: { word: string; start: number; end: number }[];
    };
    const fullTranscript = insights.transcript || "";
    if (!fullTranscript) {
      return [
        { time: 0, text: "No transcript available. This may be an older recording processed before transcript storage was implemented." }
      ];
    }
    const sentences = fullTranscript.match(/[^.!?]+[.!?]+/g) || [fullTranscript];
    const wordTimestamps = Array.isArray(insights.word_timestamps) ? insights.word_timestamps : [];

    if (wordTimestamps.length > 0) {
      let wordCursor = 0;
      return sentences.map((sentence) => {
        const wordsInSentence = sentence.trim().split(/\s+/).filter(Boolean).length;
        const startSec = wordTimestamps[Math.min(wordCursor, wordTimestamps.length - 1)]?.start ?? 0;
        wordCursor += wordsInSentence;
        return {
          time: Math.max(0, Math.floor(startSec)),
          text: sentence.trim(),
        };
      });
    }

    const avgDuration = (recording?.duration_seconds || 60) / sentences.length;
    return sentences.map((sentence: string, index: number) => ({
      time: Math.floor(index * avgDuration),
      text: sentence.trim()
    }));
  }, [recording]);

  const handleSeek = useCallback((time: number) => {
    setCurrentTime(time);
    if (videoRef.current) {
      videoRef.current.currentTime = time;
      videoRef.current.play();
    }
  }, []);

  const handlePlayAgain = () => {
    const levelId = lastResult?.level.id;
    setShowComplete(false);
    clearLastResult();
    if (levelId) {
      navigate(`/record?level=${levelId}`);
    }
  };

  const handleNextLevel = () => {
    const next = lastResult ? PLAY_LEVELS.find((l) => l.level === lastResult.level.level + 1) ?? null : null;
    const clearedLevel = lastResult?.level.level;
    setShowComplete(false);
    clearLastResult();
    if (next) {
      if (isUnlocked(next.level)) {
        navigate(`/record?level=${next.id}`);
      } else {
        toast({
          title: 'Level Locked 🔒',
          description: `Clear Level ${clearedLevel} to unlock Level ${next.level}.`,
          variant: 'destructive',
        });
      }
    }
  };

  const handleCompleteClose = () => {
    setShowComplete(false);
    clearLastResult();
  };

  return (
    <Layout>
      <div className="min-h-screen bg-background">
        {/* Back action in content area (no duplicate nav header) */}
        <div className="container mx-auto px-4 py-4 max-w-7xl space-y-8">
          <Button
            variant="outline"
            onClick={() => navigate(backPath)}
            className="gap-2 text-muted-foreground hover:text-foreground hover:bg-muted"
          >
            <ArrowLeft className="h-4 w-4" />
            {backText}
          </Button>

          {recording && (
            <div className="text-sm font-medium text-muted-foreground">
              {new Date(recording.created_at).toLocaleDateString('en-US', {
                month: 'long',
                day: 'numeric',
                year: 'numeric',
              })} • {new Date(recording.created_at).toLocaleTimeString('en-US', {
                hour: '2-digit',
                minute: '2-digit'
              })}
            </div>
          )}
          {/* Loading State */}
          {isLoading && (
            <div className="space-y-8">
              <div className="grid grid-cols-1 lg:grid-cols-12 gap-8">
                <div className="lg:col-span-4 space-y-4">
                  <div className="h-64 bg-muted rounded-2xl" />
                </div>
                <div className="lg:col-span-8 space-y-4">
                  <div className="h-32 bg-muted rounded-2xl" />
                  <div className="grid grid-cols-3 gap-4">
                    <div className="h-32 bg-muted rounded-2xl" />
                    <div className="h-32 bg-muted rounded-2xl" />
                    <div className="h-32 bg-muted rounded-2xl" />
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* Error State */}
          {error && (
            <Alert variant="destructive" className="max-w-2xl mx-auto mt-8">
              <AlertCircle className="h-4 w-4" />
              <AlertTitle>Error Loading Analysis</AlertTitle>
              <AlertDescription>
                {error instanceof Error ? error.message : 'Failed to load analysis. The recording may not exist or you may not have permission to view it.'}
              </AlertDescription>
              <div className="mt-4 flex gap-2">
                <Button variant="outline" onClick={() => navigate('/gallery')}>
                  Go to Gallery
                </Button>
                <Button variant="outline" onClick={() => navigate('/record')}>
                  <Upload className="h-4 w-4 mr-2" />
                  Upload New Video
                </Button>
              </div>
            </Alert>
          )}

          {/* No Feedback State */}
          {recording && !recording.feedback && !isLoading && (
            <Card className="max-w-2xl mx-auto mt-12 text-center py-12 border-primary/20">
              <CardContent>
                <div className="w-16 h-16 bg-primary/10 rounded-full flex items-center justify-center mx-auto mb-6">
                  <AlertCircle className="h-8 w-8 text-primary" />
                </div>
                <h3 className="text-2xl font-bold text-foreground mb-2">Analysis In Progress</h3>
                <p className="text-muted-foreground mb-8 max-w-md mx-auto">
                  We're currently processing your video. This usually takes about 1-2 minutes. Please check back shortly.
                </p>
                <Button onClick={() => window.location.reload()} size="lg" className="bg-primary text-primary-foreground hover:bg-primary/90">
                  Refresh Page
                </Button>
              </CardContent>
            </Card>
          )}

          {/* Main Content */}
          {analysisData && !isLoading && (
            <div className="space-y-12">
              {/* Top Section: Video & Primary Metrics */}
                {/* Single Column Layout Flow */}
                <div className="w-full max-w-[1280px] mx-auto">
                  <AnalysisResults 
                    analysis={analysisData} 
                    onSeek={handleSeek}
                    videoNode={
                      <div className="bg-card rounded-[20px] border border-border p-3 overflow-hidden h-full flex flex-col justify-center relative group">
                        <div className="bg-card rounded-xl shadow-sm overflow-hidden aspect-video relative flex-shrink-0">
                          {(() => {
                            if (!recording?.video_url || recording?.source_deleted_at || !signedVideoUrl) {
                              return (
                                <div className="absolute inset-0 flex flex-col items-center justify-center bg-muted text-muted-foreground/60 px-4 text-center">
                                  <AlertCircle className="h-8 w-8 mb-2" />
                                  <p className="text-sm font-medium text-foreground">
                                    {recording?.source_deleted_at
                                      ? 'Original Video Deleted per Privacy Policy'
                                      : videoUrlError
                                      ? 'Video Playback Unavailable'
                                      : 'Loading Secure Video...'}
                                  </p>
                                  {videoUrlError && (
                                    <p className="text-xs text-muted-foreground mt-1">{videoUrlError}</p>
                                  )}
                                </div>
                              );
                            }

                            return (
                              <video 
                                ref={videoRef}
                                key={signedVideoUrl}
                                controls 
                                className="w-full h-full object-cover rounded-xl"
                                preload="metadata"
                                onPlay={() => setIsPlaying(true)}
                                onPause={() => setIsPlaying(false)}
                                onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
                              >
                                <source src={signedVideoUrl} type="video/mp4" />
                                <source src={signedVideoUrl} type="video/webm" />
                                Your browser does not support the video tag.
                              </video>
                            );
                          })()}
                        </div>
                        
                        <div className="mt-4 px-2 pb-2">
                          <h1 className="text-lg font-bold text-foreground leading-tight mb-1">
                            {recording?.title || 'Untitled Session'}
                          </h1>
                          <p className="text-sm text-muted-foreground truncate">{recording?.description || 'Your video recording'}</p>
                        </div>
                      </div>
                    }
                    transcriptNode={
                      <TranscriptViewer 
                        transcript={displayTranscript} 
                        currentTime={currentTime} 
                        onSeek={handleSeek} 
                      />
                    }
                  />
                </div>

              {/* Footer Actions */}
              <div className="border-t border-border p-4 sm:flex sm:items-center sm:justify-between sm:gap-4 lg:static">
                <div className="flex flex-col sm:flex-row gap-3 justify-center sm:justify-start">
                  <Button 
                    variant="outline" 
                    onClick={() => navigate('/gallery')} 
                    className="text-foreground border-border hover:bg-muted"
                  >
                    Back to Gallery
                  </Button>
                  {analysisData && (
                    <ExportButton analysisData={analysisData} transcript={displayTranscript} recording={recording} />
                  )}
                </div>
                <Button 
                  onClick={() => navigate('/record')} 
                  className="bg-primary text-primary-foreground hover:bg-primary/90 font-medium shadow-sm"
                >
                  <Upload className="h-4 w-4 mr-2" />
                  Record Another Session
                </Button>
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Play Mode Level Completion Celebration */}
      <LevelCompleteModal
        open={showComplete}
        result={lastResult}
        onClose={handleCompleteClose}
        onPlayAgain={handlePlayAgain}
        onNextLevel={handleNextLevel}
      />
    </Layout>
  );
};

export default Analysis;
