// Learn mode landing page: the redesigned lesson path inside AppLayout.
import { useEffect, useState } from 'react'; // hooks: load saved progress once and keep it in state
import { Link } from 'react-router-dom'; // Link for in-app navigation, never <a href>
import { // lucide icons used on the lesson tiles
  ArrowRight, // arrow in the Learn-to-Play buttons
  BookOpen, // fallback icon for unknown lesson ids
  Clock3, // icon for the pace lesson
  Gamepad2, // icon for the Play hand-off card
  LucideIcon, // type for an icon component
  MessageCircle, // icon for the filler words lesson
  Mic2, // icon for the voice lesson
  Sparkles, // icon for the tone lesson
  Users, // icon for the posture lesson
} from 'lucide-react';
import { AppLayout } from '@/components/AppLayout'; // app shell with top bar and sidebar
import { Card } from '@/components/ui/card'; // simple card container
import { Button } from '@/components/ui/button'; // shadcn button, green via className
import { Badge } from '@/components/ui/badge'; // small status tag
import { learnLessons } from '@/data/learnLessons'; // the guided lesson catalog
import { flashLessons } from '@/data/flashLessons'; // the flashcard lessons catalog
import type { Level } from '@/data/learnTypes'; // easy / medium / hard type
import { cn } from '@/lib/utils'; // cn joins class names

// Saved progress shape written by each lesson on completion.
interface LessonProgress {
  done?: boolean; // true once the lesson is finished
  stars?: number; // stars earned, 0 to 3
  xp?: number; // XP earned
}
// Progress for every lesson, keyed by lesson id.
type ProgressMap = Record<string, LessonProgress>;
// One entry of the icon lookup.
type IconMap = Record<string, LucideIcon>;

// The three flashcard levels, in order, with emoji, promise, and gradient colours.
const levels: { key: Level; label: string; emoji: string; promise: string; band: string; tileBg: string }[] = [
  {
    key: 'easy', // beginner level
    label: 'Easy', // display label
    emoji: '🌱', // level emoji
    promise: 'Warm up and build the basics.', // one-line promise
    band: 'from-green-500 to-emerald-600', // header band gradient
    tileBg: 'bg-green-100', // emoji square background
  },
  {
    key: 'medium', // intermediate level
    label: 'Medium', // display label
    emoji: '🔥', // level emoji
    promise: 'Sharpen your voice, structure and listening.', // one-line promise
    band: 'from-amber-500 to-orange-600', // header band gradient
    tileBg: 'bg-amber-100', // emoji square background
  },
  {
    key: 'hard', // advanced level
    label: 'Hard', // display label
    emoji: '🚀', // level emoji
    promise: 'Stories, pressure and full interviews.', // one-line promise
    band: 'from-rose-500 to-pink-600', // header band gradient
    tileBg: 'bg-rose-100', // emoji square background
  },
];

// Emoji per flashcard lesson id; unknown ids fall back to 📘.
const flashEmojis: Record<string, string> = {
  'tongue-twisters': '👅', // warm-up twisters
  'seven-cs': '🔤', // 7 Cs of communication
  'starting-a-conversation': '💬', // conversation opener
  'eye-contact-body-language': '👀', // body language
  'voice-3p': '🎚️', // pitch, pace, pause
  'prep-structure': '🧱', // PREP structure
  'listen-like-a-pro': '👂', // active listening
  'five-habits-to-stop': '🛑', // habits to stop
  'storytelling-car': '📖', // CAR storytelling
  'using-humor': '😄', // humor
  'staying-calm-in-conflict': '🧘', // conflict calm
  'thinking-fast-under-pressure': '⚡', // thinking fast
  'calm-and-grounded': '🌿', // breathing and calm
  'build-your-confidence': '💪', // confidence building
  'clean-speech': '🧼', // filler words
  'steady-pace': '🥁', // speaking pace
  'pitch-command': '🎤', // elevator pitch
  'full-command': '🏆', // interview command
};
// Emoji helper for a flashcard lesson id.
const emojiFor = (id: string) => flashEmojis[id] ?? '📘';

// Icon per guided lesson id; unknown ids fall back to BookOpen at render time.
const lessonIcons: IconMap = {
  'cutting-filler-words': MessageCircle, // filler words lesson icon
  'finding-your-pace': Clock3, // pacing lesson icon
  'posture-and-body-language': Users, // posture lesson icon
  'voice-energy-and-volume': Mic2, // voice lesson icon
  'tone-and-expression': Sparkles, // tone lesson icon
  'structuring-your-thoughts': BookOpen, // structure lesson icon
};

// Tile colour classes per guided lesson id, so colours never depend on list order.
const lessonTiles: Record<string, string> = {
  'cutting-filler-words': 'bg-rose-100 text-rose-600', // warm rose tile
  'finding-your-pace': 'bg-sky-100 text-sky-600', // cool sky tile
  'posture-and-body-language': 'bg-violet-100 text-violet-600', // violet tile
  'voice-energy-and-volume': 'bg-amber-100 text-amber-600', // amber tile
  'tone-and-expression': 'bg-fuchsia-100 text-fuchsia-600', // fuchsia tile
  'structuring-your-thoughts': 'bg-emerald-100 text-emerald-600', // emerald tile
};
// Tile colour for a guided lesson id, with a neutral default.
const tileClassFor = (id: string) => lessonTiles[id] ?? 'bg-muted text-muted-foreground';
// Icon component for a guided lesson id, with a neutral default.
const iconFor = (id: string) => lessonIcons[id] ?? BookOpen;

const Learn = () => { // the page: a function that returns UI
  // Saved progress per lesson id; starts empty so the first paint has no tags.
  const [progress, setProgress] = useState<ProgressMap>({});
  // Total minutes across all flashcard lessons.
  const totalMinutes = flashLessons.reduce((sum, lesson) => sum + lesson.minutes, 0);
  // First easy flashcard lesson for the banner CTA, guarded if list is empty.
  const firstEasy = flashLessons.find((lesson) => lesson.level === 'easy') ?? flashLessons[0];
  // Guided lessons that are open or already completed.
  const visibleGuided = learnLessons.filter(
    (lesson) => lesson.available || progress[lesson.id]?.done === true,
  );
  // Count of locked guided lessons that are not shown yet.
  const lockedCount = learnLessons.length - visibleGuided.length;
  // How many guided lessons are done, for the progress card.
  const doneCount = learnLessons.filter((lesson) => progress[lesson.id]?.done).length;
  // Percent of the guided path finished; guarded against dividing by zero.
  const percent = learnLessons.length === 0
    ? 0 // nothing to divide by
    : Math.round((doneCount / learnLessons.length) * 100); // rounded share of done lessons

  // Read saved progress once after the first render.
  useEffect(() => {
    // Build the map locally so one bad entry never breaks the page.
    const next: ProgressMap = {};
    // Check each lesson in the catalog.
    learnLessons.forEach((lesson) => {
      // Storage can throw (private mode, blocked cookies), so guard every read.
      try {
        // Read the raw JSON string for this lesson.
        const raw = localStorage.getItem(`learn:${lesson.id}`);
        // Only parse when something was actually saved.
        if (raw) next[lesson.id] = JSON.parse(raw) as LessonProgress;
      } catch {
        // Ignore broken JSON or storage errors and treat the lesson as not done.
      }
    });
    // Hand the collected map to state so the cards re-render.
    setProgress(next);
  }, []); // empty list: run once on mount

  return ( // what to draw
    <AppLayout>
      {/* single content column, centred and capped in width */}
      <div className="mx-auto max-w-6xl">
        {/* top green gradient banner */}
        <div className="rounded-3xl bg-gradient-to-br from-green-600 via-emerald-600 to-teal-700 p-7 text-white shadow-lg md:p-9">
          {/* main banner heading */}
          <h1 className="text-3xl font-bold tracking-tight md:text-4xl">
            Speak with confidence, one card at a time.
          </h1>
          {/* banner subtitle using the live lesson count */}
          <p className="mt-2 max-w-2xl text-sm text-white/90 md:text-base">
            {flashLessons.length} short lessons. Flip cards, hear the difference, try it out loud.
          </p>
          {/* summary chips row */}
          <div className="mt-5 flex flex-wrap gap-2">
            {/* total flashcard lessons chip */}
            <span className="rounded-full bg-white/15 px-3 py-1 text-xs font-semibold backdrop-blur-sm">
              {flashLessons.length} lessons
            </span>
            {/* total minutes chip */}
            <span className="rounded-full bg-white/15 px-3 py-1 text-xs font-semibold backdrop-blur-sm">
              about {totalMinutes} min in total
            </span>
            {/* per-lesson length chip */}
            <span className="rounded-full bg-white/15 px-3 py-1 text-xs font-semibold backdrop-blur-sm">
              3 min each
            </span>
          </div>
          {/* white CTA button to start the first easy lesson */}
          {firstEasy && (
            <div className="mt-6">
              <Button
                asChild
                className="bg-white font-semibold text-green-700 hover:bg-green-50"
              >
                <Link to={`/learn/flash/${firstEasy.id}`}>
                  Start with {firstEasy.title} <ArrowRight className="ml-1.5 h-4 w-4" />
                </Link>
              </Button>
            </div>
          )}
        </div>

        {/* flashcard lessons, grouped by level */}
        <div className="mt-10">
          {/* section heading */}
          <h2 className="text-xl font-bold">Flashcard lessons</h2>
          {/* section subtitle using live lesson count */}
          <p className="mt-1 text-sm text-muted-foreground">
            {flashLessons.length} quick lessons, from warm-up to pro level.
          </p>
          {levels.map((lvl) => { // one block per level: easy, medium, hard
            const items = flashLessons.filter((l) => l.level === lvl.key); // only the lessons of this level
            return ( // the block for this level
              <div key={lvl.key} className="mt-8">
                {/* coloured gradient header band for this level */}
                <div
                  className={cn(
                    'flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-gradient-to-r px-5 py-3.5 text-white shadow-sm',
                    lvl.band,
                  )}
                >
                  {/* left side: emoji, level name, and one-line promise */}
                  <div className="flex items-center gap-3">
                    <span className="text-2xl" aria-hidden="true">{lvl.emoji}</span>
                    <div>
                      <h3 className="text-base font-bold">{lvl.label}</h3>
                      <p className="text-xs text-white/90">{lvl.promise}</p>
                    </div>
                  </div>
                  {/* right side: lesson count chip */}
                  <span className="rounded-full bg-white/20 px-3 py-1 text-xs font-semibold">
                    {items.length} lessons
                  </span>
                </div>
                {/* responsive grid: 1 col mobile, 2 sm, 3 lg */}
                <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                  {items.map((lesson) => ( // one tile per lesson
                    <Link
                      key={lesson.id}
                      to={`/learn/flash/${lesson.id}`}
                      className="group block rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-green-600 focus-visible:ring-offset-2"
                    >
                      {/* tile card with hover lift */}
                      <Card className="flex h-full items-center gap-4 p-4 transition-all duration-200 group-hover:-translate-y-1 group-hover:shadow-lg">
                        {/* big emoji inside a coloured rounded square */}
                        <span
                          className={cn(
                            'flex h-12 w-12 shrink-0 items-center justify-center rounded-xl text-2xl',
                            lvl.tileBg,
                          )}
                          aria-hidden="true"
                        >
                          {emojiFor(lesson.id)}
                        </span>
                        {/* lesson title and card/minute summary */}
                        <div className="min-w-0">
                          <h4 className="text-base font-semibold leading-snug">{lesson.title}</h4>
                          <p className="mt-1 text-sm text-muted-foreground">
                            {lesson.cards.length} cards, {lesson.minutes} min
                          </p>
                        </div>
                      </Card>
                    </Link>
                  ))}
                </div>
              </div>
            );
          })}
        </div>

        {/* guided lessons section, placed below the flashcards */}
        <div className="mt-12">
          {/* progress card with Guided lessons caption */}
          <Card className="p-6">
            {/* row holding the numbers and the percent */}
            <div className="flex items-center justify-between gap-4">
              {/* left side: what the bar means */}
              <div>
                {/* small caption */}
                <p className="text-sm font-medium text-muted-foreground">Guided lessons</p>
                {/* count line */}
                <p className="mt-1 text-lg font-semibold">
                  {doneCount} of {learnLessons.length} lessons completed
                </p>
              </div>
              {/* right side: percent number */}
              <span className="text-3xl font-bold">{percent}%</span>
            </div>
            {/* grey bar behind */}
            <div className="mt-4 h-3 w-full overflow-hidden rounded-full bg-muted">
              {/* green bar fills to the percent */}
              <div
                className="h-full bg-green-500 transition-all"
                style={{ width: `${percent}%` }}
              />
            </div>
          </Card>

          {/* responsive grid of available or completed guided lesson cards */}
          <div className="mt-6 grid gap-5 md:grid-cols-2 lg:grid-cols-3">
            {visibleGuided.map((lesson) => {
              // progress saved for this lesson, if any
              const saved = progress[lesson.id];
              // true when this lesson has been finished
              const isDone = saved?.done === true;
              // stars clamped to 0..3
              const stars = Math.min(3, Math.max(0, Math.round(saved?.stars ?? 0)));
              // icon component chosen by lesson id
              const Icon = iconFor(lesson.id);
              // tag shown in the card corner
              const tag = isDone ? 'Complete' : 'Available';
              // tag colours per state
              const tagClass = isDone
                ? 'bg-green-100 text-green-700 hover:bg-green-100' // done
                : 'bg-sky-100 text-sky-700 hover:bg-sky-100'; // open
              return (
                <Card
                  key={lesson.id}
                  className="flex flex-col p-5 transition-all duration-200 hover:-translate-y-1 hover:shadow-lg"
                >
                  {/* top row: icon tile and status tag */}
                  <div className="flex items-start justify-between">
                    {/* coloured icon tile */}
                    <span className={cn('flex h-11 w-11 items-center justify-center rounded-xl', tileClassFor(lesson.id))}>
                      {/* the lesson icon */}
                      <Icon className="h-5 w-5" />
                    </span>
                    {/* status tag */}
                    <Badge className={tagClass}>{tag}</Badge>
                  </div>
                  {/* lesson title */}
                  <h3 className="mt-4 text-base font-semibold">{lesson.title}</h3>
                  {/* lesson topic */}
                  <p className="mt-1 text-sm text-muted-foreground">{lesson.topic}</p>
                  {/* stars and duration row */}
                  <div className="mt-3 flex items-center justify-between text-sm">
                    {/* stars only when completed */}
                    <span
                      aria-label={`${stars} of 3 stars`}
                      className={isDone ? 'text-amber-500' : 'text-muted-foreground/40'}
                    >
                      {[1, 2, 3].map((n) => (
                        <span key={n}>{isDone && n <= stars ? '★' : '☆'}</span>
                      ))}
                    </span>
                    {/* lesson length */}
                    <span className="text-muted-foreground">{lesson.minutes} min</span>
                  </div>
                  {/* action area pushed to the card bottom */}
                  <div className="mt-5">
                    {isDone ? (
                      <Button asChild variant="outline" className="w-full">
                        {/* replay link for a finished lesson */}
                        <Link to={`/learn/${lesson.id}`}>Replay lesson</Link>
                      </Button>
                    ) : (
                      <Button
                        asChild
                        className="w-full bg-green-600 text-white hover:bg-green-700"
                      >
                        {/* green start button for an open lesson */}
                        <Link to={`/learn/${lesson.id}`}>Start lesson</Link>
                      </Button>
                    )}
                    {/* Hand-off to the matching Play level, when that lesson is open. */}
                    {lesson.playLevelId && (
                      <Button asChild variant="ghost" className="mt-1 w-full text-green-700 hover:text-green-800">
                        <Link to={`/play?level=${lesson.playLevelId}`}>
                          Practise in Play <ArrowRight className="ml-1 h-4 w-4" />
                        </Link>
                      </Button>
                    )}
                  </div>
                </Card>
              );
            })}
          </div>

          {/* quiet note when some guided lessons are still locked */}
          {lockedCount > 0 && (
            <p className="mt-4 text-sm text-muted-foreground">
              {lockedCount} more guided lessons are on the way.
            </p>
          )}
        </div>

        {/* Learn → Play hand-off: every lesson has one matching confidence workout. */}
        <Card className="mt-10 overflow-hidden border-green-200 bg-gradient-to-br from-green-50 via-card to-card p-6">
          <div className="flex flex-col items-start justify-between gap-4 md:flex-row md:items-center">
            <div className="flex items-start gap-3">
              <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-green-100 text-green-700">
                <Gamepad2 className="h-5 w-5" />
              </span>
              <div>
                <h2 className="text-lg font-semibold">Learned it? Now say it out loud.</h2>
                <p className="mt-1 text-sm text-muted-foreground">
                  Every lesson has a matching Play level — a short confidence workout where you use
                  what you just read and get an honest score with Mochi guiding every step.
                </p>
              </div>
            </div>
            <Button asChild className="w-full shrink-0 bg-green-600 text-white hover:bg-green-700 md:w-auto">
              <Link to="/play">
                Go to Play <ArrowRight className="ml-1.5 h-4 w-4" />
              </Link>
            </Button>
          </div>
        </Card>
      </div>
    </AppLayout>
  ); // end of what we draw
}; // end of the page function

// Default export for the /learn route.
export default Learn;
