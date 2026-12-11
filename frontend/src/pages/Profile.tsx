import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '@/contexts/AuthContext';
import { supabase } from '@/integrations/supabase/client';
import { AppLayout } from '@/components/AppLayout';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { Progress } from '@/components/ui/progress';
import { useToast } from '@/hooks/use-toast';
import { Video, Clock, TrendingUp, Edit2, Save, X, Loader2, User, Trophy, Zap, Flame, Star, CheckCircle2, Shield, Award, Medal, Target } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { usePlay } from '@/contexts/PlayContext';
import { PLAY_LEVELS, hasBadge } from '@/data/playLevels';
import { useStats } from '@/hooks/useRecordings';

export default function Profile() {
  const { user } = useAuth();
  const { xp, streak, badges, badgeDates, playerLevel, allBadges, getStatus } = usePlay();
  const { toast } = useToast();
  
  const [profile, setProfile] = useState({
    full_name: '',
    bio: '',
    avatar_url: '',
  });
  
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [isEditing, setIsEditing] = useState(false);
  const [editedProfile, setEditedProfile] = useState(profile);
  
  // Real stats from Supabase recordings/feedback via useStats()
  const { data: realStats } = useStats();
  const stats = {
    totalRecordings: realStats?.totalRecordings ?? 0,
    hoursRecorded: realStats?.totalHours ?? 0,
    averageScore: realStats?.averageScore ?? 0,
  };

  useEffect(() => {
    loadProfile();
  }, [user]);

  const loadProfile = async () => {
    try {
      if (!user) return;
      
      const { data, error } = await supabase
        .from('profiles')
        .select('full_name, bio, avatar_url')
        .eq('id', user.id)
        .single();

      if (error) throw error;
      if (data) {
        setProfile(data);
        setEditedProfile(data);
      }
    } catch (error) {
      console.error('Error loading profile:', error);
    } finally {
      setLoading(false);
    }
  };

  const handleSave = async () => {
    try {
      setSaving(true);
      
      if (!user?.id) {
        throw new Error('User not authenticated');
      }

      // Use upsert to handle both insert and update cases
      const { data, error } = await supabase
        .from('profiles')
        .upsert({
          id: user.id,
          email: user.email!,
          full_name: editedProfile.full_name,
          bio: editedProfile.bio,
          updated_at: new Date().toISOString(),
        }, {
          onConflict: 'id'
        })
        .select();

      if (error) {
        console.error('Supabase error:', error);
        throw error;
      }

      console.log('Profile saved successfully:', data);

      setProfile(editedProfile);
      setIsEditing(false);
      
      toast({
        title: 'Profile updated',
        description: 'Your changes have been saved successfully.',
      });
    } catch (error: unknown) {
      console.error('Save error:', error);
      
      toast({
        title: 'Error',
        description: error instanceof Error ? error.message : 'Failed to update profile. Please try again.',
        variant: 'destructive',
      });
    } finally {
      setSaving(false);
    }
  };

  const handleCancel = () => {
    setEditedProfile(profile);
    setIsEditing(false);
  };

  if (loading) {
    return (
      <AppLayout>
        <div className="flex items-center justify-center min-h-[60vh]">
          <Loader2 className="h-8 w-8 animate-spin text-primary" />
        </div>
      </AppLayout>
    );
  }

  const initials = profile.full_name?.charAt(0) || user?.email?.charAt(0).toUpperCase() || 'U';

  return (
    <AppLayout>
      <div className="max-w-5xl mx-auto space-y-6">
        {/* Hero Section - Authentic, Real Data */}
        <Card className="overflow-hidden border border-border">
          <div className="bg-secondary p-8">
            <div className="flex flex-col md:flex-row items-center md:items-start gap-6">
              {/* Avatar */}
              <div className="relative group">
                <Avatar className="h-32 w-32 border border-border">
                  <AvatarImage src={profile.avatar_url} />
                  <AvatarFallback className="text-4xl bg-primary/10 text-primary font-bold">
                    {initials}
                  </AvatarFallback>
                </Avatar>
              </div>

              {/* Profile Info */}
              <div className="flex-1 text-center md:text-left space-y-4">
                {!isEditing ? (
                  <>
                    <div>
                      <h1 className="text-4xl font-bold text-foreground mb-2">
                        {profile.full_name || 'Complete Your Profile'}
                      </h1>
                      <p className="text-muted-foreground flex items-center gap-2 justify-center md:justify-start">
                        <User className="h-4 w-4" />
                        {user?.email}
                      </p>
                    </div>
                    {profile.bio && (
                      <p className="text-foreground/80 max-w-2xl">
                        "{profile.bio}"
                      </p>
                    )}
                    <Button
                      onClick={() => setIsEditing(true)}
                      className="gap-2"
                      size="lg"
                    >
                      <Edit2 className="h-4 w-4" />
                      Edit Profile
                    </Button>
                  </>
                ) : (
                  <div className="space-y-4 max-w-2xl">
                    <div className="space-y-2">
                      <Label htmlFor="edit_name">Full Name</Label>
                      <Input
                        id="edit_name"
                        value={editedProfile.full_name}
                        onChange={(e) => setEditedProfile({ ...editedProfile, full_name: e.target.value })}
                        placeholder="Your name"
                        className="text-lg"
                      />
                    </div>
                    
                    <div className="space-y-2">
                      <Label htmlFor="edit_bio">Bio</Label>
                      <Textarea
                        id="edit_bio"
                        value={editedProfile.bio}
                        onChange={(e) => setEditedProfile({ ...editedProfile, bio: e.target.value })}
                        placeholder="Tell us about yourself..."
                        rows={3}
                        maxLength={200}
                      />
                      <p className="text-xs text-muted-foreground text-right">
                        {editedProfile.bio?.length || 0}/200
                      </p>
                    </div>

                    <div className="flex gap-3">
                      <Button
                        onClick={handleSave}
                        disabled={saving}
                        className="gap-2"
                      >
                        {saving ? (
                          <>
                            <Loader2 className="h-4 w-4 animate-spin" />
                            Saving...
                          </>
                        ) : (
                          <>
                            <Save className="h-4 w-4" />
                            Save Changes
                          </>
                        )}
                      </Button>
                      <Button
                        variant="outline"
                        onClick={handleCancel}
                        disabled={saving}
                        className="gap-2"
                      >
                        <X className="h-4 w-4" />
                        Cancel
                      </Button>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </div>
        </Card>

        {/* Real Statistics - Only show if we have data */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          <Card className="border-border">
            <CardContent className="pt-6">
              <div className="flex flex-col items-center text-center space-y-3">
                <div className="p-3 rounded-full bg-primary/5">
                  <Video className="h-8 w-8 text-primary" />
                </div>
                <div>
                  <p className="text-sm text-muted-foreground font-medium">Total Recordings</p>
                  <p className="text-4xl font-bold text-primary mt-1 tabular-nums">{stats.totalRecordings}</p>
                </div>
              </div>
            </CardContent>
          </Card>

          <Card className="border-border">
            <CardContent className="pt-6">
              <div className="flex flex-col items-center text-center space-y-3">
                <div className="p-3 rounded-full bg-primary/5">
                  <Clock className="h-8 w-8 text-primary" />
                </div>
                <div>
                  <p className="text-sm text-muted-foreground font-medium">Hours Recorded</p>
                  <p className="text-4xl font-bold text-primary mt-1 tabular-nums">{stats.hoursRecorded}</p>
                </div>
              </div>
            </CardContent>
          </Card>

          <Card className="border-border">
            <CardContent className="pt-6">
              <div className="flex flex-col items-center text-center space-y-3">
                <div className="p-3 rounded-full bg-primary/5">
                  <TrendingUp className="h-8 w-8 text-primary" />
                </div>
                <div>
                  <p className="text-sm text-muted-foreground font-medium">Average Score</p>
                  <p className="text-4xl font-bold text-primary mt-1 tabular-nums">
                    {stats.averageScore > 0 ? stats.averageScore : '-'}
                  </p>
                </div>
              </div>
            </CardContent>
          </Card>
        </div>

        {/* 10-Level Speaker Mastery & Gamification */}
        <Card className="border border-border">
          <CardContent className="p-6 md:p-8 space-y-6">
            <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
              <div>
                <div className="inline-flex items-center gap-1.5 rounded-md border border-primary/30 bg-primary/5 px-2.5 py-1 text-xs font-bold text-primary uppercase tracking-wider mb-2">
                  <span>{playerLevel.currentRank.emoji}</span> Level {playerLevel.level} of 10
                </div>
                <h3 className="text-2xl font-bold text-foreground">
                  {playerLevel.currentRank.title}
                </h3>
                <p className="text-muted-foreground text-sm mt-1 max-w-xl">
                  {playerLevel.currentRank.description}
                </p>
              </div>

              <div className="flex flex-wrap gap-2">
                <span className="inline-flex items-center gap-1.5 rounded-md border border-border bg-muted px-2.5 py-1 text-xs font-semibold text-foreground">
                  <Zap className="h-3.5 w-3.5" /> {xp} XP
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-md border border-border bg-muted px-2.5 py-1 text-xs font-semibold text-foreground">
                  <Flame className="h-3.5 w-3.5" /> {streak}d Streak
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-md border border-border bg-muted px-2.5 py-1 text-xs font-semibold text-foreground">
                  <Trophy className="h-3.5 w-3.5" /> {badges.length} Badges
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-md border border-border bg-muted px-2.5 py-1 text-xs font-semibold text-foreground">
                  <Star className="h-3.5 w-3.5" /> {PLAY_LEVELS.reduce((acc, l) => acc + (getStatus(l).stars || 0), 0)} Stars
                </span>
              </div>
            </div>

            <div className="space-y-2 max-w-2xl bg-muted p-4 rounded-lg border border-border">
              <div className="flex items-center justify-between text-xs text-muted-foreground">
                <span className="font-semibold">
                  Progress to Level {playerLevel.nextRank ? playerLevel.nextRank.level : 10}: {playerLevel.nextRank ? playerLevel.nextRank.title : 'Mastery Achieved'}
                </span>
                <span className="font-semibold tabular-nums text-foreground">{playerLevel.progressPercent}%</span>
              </div>
              <Progress value={playerLevel.progressPercent} className="h-2" />
              <div className="flex items-center justify-between text-[11px] text-muted-foreground pt-1">
                <span>Active Perk: {playerLevel.currentRank.perk}</span>
                <span>{playerLevel.nextRank ? `${playerLevel.xpNeededForNextLevel} XP needed` : 'Max Rank'}</span>
              </div>
            </div>

            <div className="pt-2 flex items-center justify-between border-t border-border">
              <p className="text-xs text-muted-foreground">
                {PLAY_LEVELS.length}-Level Practice Quest: <strong className="text-foreground">{PLAY_LEVELS.filter((l) => getStatus(l).status === 'completed').length} / {PLAY_LEVELS.length} Cleared</strong>
              </p>
              <Button asChild size="sm">
                <Link to="/play">Open Play Mode</Link>
              </Button>
            </div>
          </CardContent>
        </Card>

        {/* Badges & Achievements Showcase */}
        <Card className="border border-border">
          <CardHeader>
            <div className="flex items-center justify-between">
              <div>
                <CardTitle className="flex items-center gap-2">
                  <Trophy className="h-5 w-5 text-primary" />
                  Trophy Case & Badges ({badges.length}/{allBadges.length})
                </CardTitle>
                <CardDescription className="mt-1">
                  Achievements unlocked through speaking challenges, streaks, and speech mastery.
                </CardDescription>
              </div>
            </div>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6 gap-3">
              {allBadges.map((badge) => {
                const isEarned = hasBadge(badges, badge);
                const unlockedAt = badgeDates[badge.id];
                return (
                  <div
                    key={badge.id}
                    className={`rounded-lg border p-3 flex flex-col items-center text-center ${
                      isEarned
                        ? 'bg-primary/5 border-primary/30'
                        : 'bg-muted/30 border-border/60 opacity-40'
                    }`}
                  >
                    <div className="w-12 h-12 rounded-lg bg-muted flex items-center justify-center text-xl mb-2">
                                          <Medal className="h-6 w-6 text-primary" />
                                        </div>
                    <p className="text-xs font-bold leading-tight line-clamp-1">{badge.title}</p>
                    <p className="text-[10px] text-muted-foreground mt-0.5 line-clamp-2">{badge.description}</p>
                    {isEarned ? (
                      <span className="mt-2 flex flex-col items-center gap-0.5 text-[10px] font-bold text-primary">
                        <span className="flex items-center gap-0.5">
                          <CheckCircle2 className="h-3 w-3" /> Unlocked
                        </span>
                        {unlockedAt && (
                          <span className="font-medium text-muted-foreground">
                            {new Date(unlockedAt).toLocaleDateString()}
                          </span>
                        )}
                      </span>
                    ) : (
                      <span className="mt-2 text-[10px] text-muted-foreground font-medium">Locked</span>
                    )}
                  </div>
                );
              })}
            </div>
          </CardContent>
        </Card>

        {/* Getting Started Card - Only show if profile incomplete */}
        {(!profile.full_name || !profile.bio) && !isEditing && (
          <Card className="border border-border">
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Badge variant="outline" className="bg-primary text-primary-foreground">New</Badge>
                Complete Your Profile
              </CardTitle>
              <CardDescription>
                Add your name and bio to personalize your experience
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button onClick={() => setIsEditing(true)} className="gap-2">
                <Edit2 className="h-4 w-4" />
                Get Started
              </Button>
            </CardContent>
          </Card>
        )}
      </div>
    </AppLayout>
  );
}
