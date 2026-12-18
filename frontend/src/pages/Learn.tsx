import { useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, BookOpen, MessageCircle, Sparkles } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { LearnWorkspace } from "@/components/learn/LearnWorkspace";
import { learnLessons } from "@/data/flashLessons";
import {
  loadLastActiveLearnLessonId,
  loadLearnProgress,
  type LearnProgress,
} from "@/data/learnProgress";
import type { Level } from "@/data/learnTypes";

const levels: { key: Level; label: string; description: string; style: string }[] = [
  { key: "easy", label: "Easy", description: "Build the foundations.", style: "border-emerald-200 bg-emerald-50" },
  { key: "medium", label: "Medium", description: "Strengthen everyday communication.", style: "border-amber-200 bg-amber-50" },
  { key: "hard", label: "Hard", description: "Practise high-pressure communication.", style: "border-rose-200 bg-rose-50" },
];

function ConversationIllustration() {
  return (
    <figure
      className="rounded-3xl border border-white/15 bg-white/10 p-5 backdrop-blur-sm"
      aria-label="Communication practice moves from listening, to organizing an idea, to responding."
    >
      <div className="grid gap-3 sm:grid-cols-3">
        {[
          { label: "Listen", icon: <MessageCircle className="h-5 w-5" aria-hidden="true" /> },
          { label: "Organize", icon: <BookOpen className="h-5 w-5" aria-hidden="true" /> },
          { label: "Respond", icon: <Sparkles className="h-5 w-5" aria-hidden="true" /> },
        ].map((step, index) => (
          <div key={step.label} className="flex min-h-32 min-w-0 flex-col items-start gap-3 rounded-2xl bg-white/95 p-4 text-slate-900">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-green-100 text-green-800">
              {step.icon}
            </span>
            <div className="w-full min-w-0">
              <p className="whitespace-nowrap text-xs font-medium uppercase tracking-wide text-muted-foreground">Step {index + 1}</p>
              <p className="break-words font-semibold leading-tight">{step.label}</p>
            </div>
          </div>
        ))}
      </div>
      <figcaption className="mt-4 text-sm leading-relaxed text-white/85">
        Good communication is a two-way skill: understand the moment, shape your thought, and meet the other person.
      </figcaption>
    </figure>
  );
}

export default function Learn() {
  const [progress] = useState<Record<string, LearnProgress>>(loadLearnProgress);
  const [lastActiveId] = useState<string | null>(loadLastActiveLearnLessonId);
  const lastCompleted = [...learnLessons].reverse().find((lesson) => progress[lesson.id]?.done);
  const nextUnfinished = lastCompleted
    ? learnLessons.find((lesson) => lesson.order > lastCompleted.order && !progress[lesson.id]?.done)
    : undefined;
  const continueLesson = learnLessons.find((lesson) => lesson.id === lastActiveId)
    ?? (lastCompleted ? nextUnfinished ?? lastCompleted : undefined);
  const firstLesson = learnLessons[0];

  return (
    <LearnWorkspace activeLessonId={null} progress={progress}>
      <div className="mx-auto max-w-5xl space-y-8">
        <section className="overflow-hidden rounded-3xl bg-gradient-to-br from-green-700 via-emerald-700 to-teal-800 p-6 text-white shadow-lg sm:p-9">
          <div className="grid items-center gap-8 lg:grid-cols-[minmax(0,1.1fr)_minmax(0,0.9fr)]">
            <div>
              <Badge className="border-white/25 bg-white/10 text-white hover:bg-white/10">Learn Mode · 18 lessons</Badge>
              <h1 className="mt-5 text-3xl font-bold tracking-tight sm:text-4xl">
                Make your ideas easier to share.
              </h1>
              <p className="mt-4 max-w-2xl leading-relaxed text-white/90">
                Practise staying grounded, speaking clearly, structuring your answers, and handling difficult conversations.
                Each lesson gives you a skill you can take into a real conversation.
              </p>
              <p className="mt-4 max-w-2xl text-sm leading-relaxed text-white/80">
                You do not need to be naturally confident to improve. Start with one small habit, try it with someone,
                and build from there.
              </p>
              <div className="mt-6 flex flex-col gap-3 sm:flex-row">
                <Button asChild size="lg" className="bg-white font-semibold text-green-900 hover:bg-green-50">
                  <Link to={`/learn/${firstLesson.id}`}>
                    Start Learning <ArrowRight className="ml-2 h-4 w-4" aria-hidden="true" />
                  </Link>
                </Button>
                {continueLesson && (
                  <Button asChild size="lg" variant="outline" className="border-white/50 bg-transparent text-white hover:bg-white/10 hover:text-white">
                    <Link to={`/learn/${continueLesson.id}`}>
                      Continue: {continueLesson.title}
                    </Link>
                  </Button>
                )}
              </div>
            </div>
            <ConversationIllustration />
          </div>
        </section>

        <section aria-labelledby="course-levels">
          <div className="mb-4">
            <h2 id="course-levels" className="text-xl font-bold">A course you can take one step at a time</h2>
            <p className="mt-1 text-sm leading-relaxed text-muted-foreground">
              The 18 lessons move from everyday foundations to more demanding conversations. Choose a level, or begin at the start.
            </p>
          </div>
          <div className="grid gap-4 md:grid-cols-3">
            {levels.map((level) => {
              const lessonCount = learnLessons.filter((lesson) => lesson.level === level.key).length;
              return (
                <Card key={level.key} className={`p-5 ${level.style}`}>
                  <h3 className="font-semibold">{level.label}</h3>
                  <p className="mt-1 text-sm text-muted-foreground">{level.description}</p>
                  <p className="mt-4 text-sm font-medium">{lessonCount} lessons</p>
                </Card>
              );
            })}
          </div>
        </section>
      </div>
    </LearnWorkspace>
  );
}
