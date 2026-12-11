import { useState, useEffect } from 'react';
import { useAuth } from '@/contexts/AuthContext';
import { AppLayout } from '@/components/AppLayout';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { assembleClientContext } from '@/lib/companion/contextAssembler';
import { UserContext } from '@/lib/companion/types';
import { CompanionChat } from '@/components/companion/CompanionChat';
import { HabitTracker } from '@/components/companion/HabitTracker';
import { GoalsAndAnchors } from '@/components/companion/GoalsAndAnchors';
import { MemoriesList } from '@/components/companion/MemoriesList';
import { Button } from '@/components/ui/button';
import { Link, useSearchParams } from 'react-router-dom';
import { getLevelById } from '@/data/playLevels';
import {
  MessageSquare,
  CheckSquare,
  Target,
  Bookmark,
  Video,
  TrendingUp,
  Mic2,
  Loader2
} from 'lucide-react';

export default function Companion() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const taskId = searchParams.get('task');
  const task = taskId ? getLevelById(taskId)?.task ?? null : null;
  const [context, setContext] = useState<UserContext>({
    name: 'User',
    bio: '',
    goals: [],
    anchors: [],
    habits: [],
    habitSummary: 'Loading...',
    recentScores: null,
    memories: [],
    task: null,
  });
  const [loading, setLoading] = useState(true);
  const [activeTab, setActiveTab] = useState('chat');

  useEffect(() => {
    loadContext();
  }, [user, taskId]);

  const loadContext = async () => {
    if (!user) return;
    try {
      setLoading(true);
      const ctx = await assembleClientContext(user.id, task);
      setContext(ctx);
    } catch (err) {
      console.error('Error loading context for companion:', err);
    } finally {
      setLoading(false);
    }
  };

  return (
    <AppLayout>
      <div className="max-w-6xl mx-auto space-y-6">
        {/* Top Header Banner */}
        <div className="bg-primary text-white rounded-2xl p-6 flex flex-col md:flex-row md:items-center md:justify-between gap-6">
          <div className="space-y-1.5">
            <h1 className="text-2xl font-bold tracking-tight">
              Welcome to Your Reflection Hub, {context.name}
            </h1>
            <p className="text-primary-foreground/80 text-sm max-w-xl leading-relaxed">
              Your personalized AI coach synthesizes your speech clarity, daily habit consistency, and life anchors to keep your growth steady.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            {context.recentScores && (
              <div className="bg-primary/10 border border-primary/20 rounded-xl px-4 py-2.5 text-center">
                <span className="text-[11px] text-primary-foreground/80 uppercase tracking-wider block font-medium">
                  Latest Speech Score
                </span>
                <span className="text-xl font-bold">{context.recentScores.overall}/100</span>
              </div>
            )}

            <Button asChild className="bg-white text-primary hover:bg-primary-foreground/10 font-semibold text-xs">
              <Link to="/record">
                <Video className="h-4 w-4 mr-1.5 text-primary" />
                Record Reflection Video
              </Link>
            </Button>
          </div>
        </div>

        {/* Unified Tabs */}
        <Tabs value={activeTab} onValueChange={setActiveTab} className="space-y-6">
          <TabsList className="bg-white border border-gray-200 p-1 rounded-xl grid grid-cols-2 md:grid-cols-4 h-auto shadow-2xs">
            <TabsTrigger
              value="chat"
              className="flex items-center gap-2 py-2.5 text-xs font-medium rounded-lg data-[state=active]:bg-emerald-600 data-[state=active]:text-white transition-all"
            >
              <MessageSquare className="h-4 w-4" />
              <span>AI Coach Chat</span>
            </TabsTrigger>

            <TabsTrigger
              value="habits"
              className="flex items-center gap-2 py-2.5 text-xs font-medium rounded-lg data-[state=active]:bg-emerald-600 data-[state=active]:text-white transition-all"
            >
              <CheckSquare className="h-4 w-4" />
              <span>Daily Habits</span>
            </TabsTrigger>

            <TabsTrigger
              value="goals"
              className="flex items-center gap-2 py-2.5 text-xs font-medium rounded-lg data-[state=active]:bg-emerald-600 data-[state=active]:text-white transition-all"
            >
              <Target className="h-4 w-4" />
              <span>Goals & Anchors</span>
            </TabsTrigger>

            <TabsTrigger
              value="memories"
              className="flex items-center gap-2 py-2.5 text-xs font-medium rounded-lg data-[state=active]:bg-emerald-600 data-[state=active]:text-white transition-all"
            >
              <Bookmark className="h-4 w-4" />
              <span>Reflections Library</span>
            </TabsTrigger>
          </TabsList>

          <TabsContent value="chat" className="mt-0 focus-visible:outline-none">
            <CompanionChat context={context} onRefreshContext={loadContext} />
          </TabsContent>

          <TabsContent value="habits" className="mt-0 focus-visible:outline-none">
            <HabitTracker onHabitsUpdated={loadContext} />
          </TabsContent>

          <TabsContent value="goals" className="mt-0 focus-visible:outline-none">
            <GoalsAndAnchors context={context} onUpdated={loadContext} />
          </TabsContent>

          <TabsContent value="memories" className="mt-0 focus-visible:outline-none">
            <MemoriesList onMemoriesUpdated={loadContext} />
          </TabsContent>
        </Tabs>
      </div>
    </AppLayout>
  );
}
