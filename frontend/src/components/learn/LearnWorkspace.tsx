import { useState, type ReactNode } from "react";
import { Link, useLocation } from "react-router-dom";
import { BookOpen, CheckCircle2, ChevronDown, Menu } from "lucide-react";
import { AppLayout } from "@/components/AppLayout";
import { Button } from "@/components/ui/button";
import { Collapsible, CollapsibleContent, CollapsibleTrigger } from "@/components/ui/collapsible";
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetTitle,
  SheetTrigger,
} from "@/components/ui/sheet";
import { learnLessons } from "@/data/flashLessons";
import type { LearnProgress } from "@/data/learnProgress";
import type { Level } from "@/data/learnTypes";

const levels: { key: Level; label: string }[] = [
  { key: "easy", label: "Easy" },
  { key: "medium", label: "Medium" },
  { key: "hard", label: "Hard" },
];

interface LearnWorkspaceProps {
  activeLessonId: string | null;
  progress: Record<string, LearnProgress>;
  children: ReactNode;
}

interface DirectoryProps {
  activeLessonId: string | null;
  progress: Record<string, LearnProgress>;
  expandedLevels: Record<Level, boolean>;
  onToggleLevel: (level: Level, open: boolean) => void;
  onNavigate?: () => void;
}

function LearnDirectory({
  activeLessonId,
  progress,
  expandedLevels,
  onToggleLevel,
  onNavigate,
}: DirectoryProps) {
  const { pathname } = useLocation();

  return (
    <nav aria-label="Learn course directory" className="space-y-2">
      <Link
        to="/learn"
        onClick={onNavigate}
        aria-current={pathname === "/learn" ? "page" : undefined}
        className={`flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-semibold transition-colors ${
          pathname === "/learn" ? "bg-green-100 text-green-900" : "text-foreground hover:bg-muted"
        }`}
      >
        <BookOpen className="h-4 w-4 shrink-0" aria-hidden="true" />
        Welcome
      </Link>

      {levels.map((level) => {
        const lessons = learnLessons.filter((lesson) => lesson.level === level.key);
        const isOpen = expandedLevels[level.key];

        return (
          <Collapsible
            key={level.key}
            open={isOpen}
            onOpenChange={(open) => onToggleLevel(level.key, open)}
          >
            <CollapsibleTrigger
              className="flex w-full items-center justify-between rounded-lg px-3 py-2 text-sm font-semibold text-muted-foreground hover:bg-muted hover:text-foreground"
              aria-label={`${isOpen ? "Collapse" : "Expand"} ${level.label} lessons`}
            >
              <span className="flex items-center gap-2">
                <span aria-hidden="true" className={`h-2 w-2 rounded-full ${
                  level.key === "easy" ? "bg-emerald-500" : level.key === "medium" ? "bg-amber-500" : "bg-rose-500"
                }`} />
                {level.label}
                <span className="text-xs font-normal">({lessons.length})</span>
              </span>
              <ChevronDown className={`h-4 w-4 transition-transform ${isOpen ? "rotate-180" : ""}`} aria-hidden="true" />
            </CollapsibleTrigger>
            <CollapsibleContent>
              <ol className="ml-3 space-y-1 border-l pl-3 pt-1">
                {lessons.map((lesson) => {
                  const isActive = activeLessonId === lesson.id;
                  const isComplete = progress[lesson.id]?.done === true;

                  return (
                    <li key={lesson.id}>
                      <Link
                        to={`/learn/${lesson.id}`}
                        onClick={onNavigate}
                        aria-current={isActive ? "page" : undefined}
                        className={`flex min-h-9 items-start gap-2 rounded-md px-2 py-2 text-sm leading-snug transition-colors ${
                          isActive
                            ? "bg-green-100 font-semibold text-green-950 ring-1 ring-inset ring-green-200"
                            : "text-muted-foreground hover:bg-muted hover:text-foreground"
                        }`}
                      >
                        <span className="min-w-0 flex-1">{lesson.title}</span>
                        {isComplete && (
                          <span className="shrink-0" title="Completed">
                            <CheckCircle2 className="h-4 w-4 text-green-600" aria-hidden="true" />
                            <span className="sr-only">Completed</span>
                          </span>
                        )}
                      </Link>
                    </li>
                  );
                })}
              </ol>
            </CollapsibleContent>
          </Collapsible>
        );
      })}
    </nav>
  );
}

export function LearnWorkspace({ activeLessonId, progress, children }: LearnWorkspaceProps) {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [expandedLevels, setExpandedLevels] = useState<Record<Level, boolean>>({
    easy: true,
    medium: true,
    hard: true,
  });

  const toggleLevel = (level: Level, open: boolean) => {
    setExpandedLevels((current) => ({ ...current, [level]: open }));
  };

  return (
    <AppLayout>
      <div className="mx-auto max-w-[1480px]">
        <div className="mb-4 md:hidden">
          <Sheet open={mobileOpen} onOpenChange={setMobileOpen}>
            <SheetTrigger asChild>
              <Button variant="outline" className="w-full justify-start gap-2" aria-label="Open lesson directory">
                <Menu className="h-4 w-4" aria-hidden="true" />
                Lesson directory
              </Button>
            </SheetTrigger>
            <SheetContent side="left" className="w-[min(22rem,88vw)] overflow-y-auto p-5">
              <SheetTitle className="pr-8">Learn Mode</SheetTitle>
              <SheetDescription className="sr-only">Choose a lesson or return to the course welcome page.</SheetDescription>
              <div className="mt-5">
                <LearnDirectory
                  activeLessonId={activeLessonId}
                  progress={progress}
                  expandedLevels={expandedLevels}
                  onToggleLevel={toggleLevel}
                  onNavigate={() => setMobileOpen(false)}
                />
              </div>
            </SheetContent>
          </Sheet>
        </div>

        <div className="md:grid md:grid-cols-[17rem_minmax(0,1fr)] md:items-start md:gap-8">
          <aside className="sticky top-4 hidden max-h-[calc(100vh-2rem)] overflow-y-auto rounded-2xl border bg-card p-4 md:block">
            <h2 className="mb-4 px-3 text-lg font-bold">Learn Mode</h2>
            <LearnDirectory
              activeLessonId={activeLessonId}
              progress={progress}
              expandedLevels={expandedLevels}
              onToggleLevel={toggleLevel}
            />
          </aside>
          <div className="min-w-0">{children}</div>
        </div>
      </div>
    </AppLayout>
  );
}
