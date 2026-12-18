import { useState } from "react";
import { CheckCircle2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { LearnDiagram } from "@/components/learn/LearnDiagram";
import VideoEmbed from "@/components/VideoEmbed";
import type { LearnContentBlock, LearnLesson } from "@/data/learnTypes";

interface LearnCourseProps {
  lesson: LearnLesson;
  completed: boolean;
  onComplete: () => void;
}

function ContentBlock({
  block,
  index,
  selectedAnswer,
  onSelectAnswer,
}: {
  block: LearnContentBlock;
  index: number;
  selectedAnswer: number | undefined;
  onSelectAnswer: (answer: number) => void;
}) {
  if (block.type === "paragraph") {
    return (
      <section key={index} aria-labelledby={block.heading ? `lesson-block-${index}` : undefined}>
        {block.heading && <h2 id={`lesson-block-${index}`} className="mb-2 text-lg font-semibold">{block.heading}</h2>}
        <Card className="space-y-3 p-5 leading-relaxed">
          {block.paragraphs.map((paragraph) => <p key={paragraph}>{paragraph}</p>)}
        </Card>
      </section>
    );
  }

  if (block.type === "example") {
    return (
      <section key={index} aria-labelledby={`lesson-block-${index}`}>
        <h2 id={`lesson-block-${index}`} className="mb-2 text-lg font-semibold">{block.heading}</h2>
        <Card className="space-y-3 border-sky-200 bg-sky-50 p-5">
          <p className="leading-relaxed">{block.context}</p>
          <div className="space-y-2 border-l-2 border-sky-400 pl-4">
            {block.lines.map((line, lineIndex) => (
              <p key={`${line.speaker}-${lineIndex}`} className="leading-relaxed">
                <span className="font-semibold">{line.speaker}: </span>{line.text}
              </p>
            ))}
          </div>
          {block.explanation && <p className="text-sm leading-relaxed text-muted-foreground">{block.explanation}</p>}
        </Card>
      </section>
    );
  }

  if (block.type === "steps") {
    return (
      <section key={index} aria-labelledby={`lesson-block-${index}`}>
        <h2 id={`lesson-block-${index}`} className="mb-2 text-lg font-semibold">{block.heading}</h2>
        <Card className="space-y-4 p-5">
          {block.introduction && <p className="leading-relaxed">{block.introduction}</p>}
          <ol className="space-y-4">
            {block.steps.map((step, stepIndex) => (
              <li key={step.title} className="flex gap-3">
                <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-green-100 text-sm font-bold text-green-800">
                  {stepIndex + 1}
                </span>
                <div>
                  <h3 className="font-semibold">{step.title}</h3>
                  <p className="mt-1 leading-relaxed text-muted-foreground">{step.detail}</p>
                </div>
              </li>
            ))}
          </ol>
        </Card>
      </section>
    );
  }

  if (block.type === "list") {
    return (
      <section key={index} aria-labelledby={`lesson-block-${index}`}>
        <h2 id={`lesson-block-${index}`} className="mb-2 text-lg font-semibold">{block.heading}</h2>
        <Card className="space-y-3 p-5">
          {block.introduction && <p className="leading-relaxed">{block.introduction}</p>}
          <ul className="space-y-3">
            {block.items.map((item) => (
              <li key={item.title} className="border-l-2 border-emerald-500 pl-4">
                <h3 className="font-semibold">{item.title}</h3>
                <p className="mt-1 leading-relaxed text-muted-foreground">{item.detail}</p>
              </li>
            ))}
          </ul>
        </Card>
      </section>
    );
  }

  if (block.type === "practice") {
    return (
      <section key={index} aria-labelledby={`lesson-block-${index}`}>
        <h2 id={`lesson-block-${index}`} className="mb-2 text-lg font-semibold">{block.heading}</h2>
        <Card className="space-y-3 border-amber-200 bg-amber-50 p-5">
          <p className="leading-relaxed">{block.instructions}</p>
          {block.steps && (
            <ol className="list-decimal space-y-2 pl-5 leading-relaxed">
              {block.steps.map((step) => <li key={step}>{step}</li>)}
            </ol>
          )}
          {block.successSignal && (
            <p className="text-sm font-medium text-amber-950">Notice: {block.successSignal}</p>
          )}
        </Card>
      </section>
    );
  }

  if (block.type === "check") {
    const answered = selectedAnswer !== undefined;

    return (
      <section key={index} aria-labelledby={`lesson-block-${index}`}>
        <h2 id={`lesson-block-${index}`} className="mb-2 text-lg font-semibold">Pause and check</h2>
        <Card className="space-y-4 p-5">
          <p className="font-semibold">{block.question}</p>
          <div className="grid gap-2">
            {block.options.map((option, optionIndex) => {
              const isSelected = selectedAnswer === optionIndex;
              const isCorrect = optionIndex === block.answerIndex;
              const resultClass = !answered
                ? "border-border hover:border-green-500"
                : isCorrect
                  ? "border-green-600 bg-green-50"
                  : isSelected
                    ? "border-rose-500 bg-rose-50"
                    : "border-border opacity-70";

              return (
                <button
                  key={option}
                  type="button"
                  className={`rounded-xl border p-3 text-left transition-colors ${resultClass}`}
                  onClick={() => onSelectAnswer(optionIndex)}
                  disabled={answered}
                >
                  {option}
                </button>
              );
            })}
          </div>
          {answered && <p role="status" className="leading-relaxed">{block.explanation}</p>}
        </Card>
      </section>
    );
  }

  return (
    <aside key={index} className="rounded-2xl border border-green-200 bg-green-50 p-5">
      <h2 className="font-semibold">{block.heading}</h2>
      <p className="mt-2 leading-relaxed">{block.text}</p>
    </aside>
  );
}

export function LearnCourse({ lesson, completed, onComplete }: LearnCourseProps) {
  const [selectedAnswers, setSelectedAnswers] = useState<Record<number, number>>({});
  const [saveError, setSaveError] = useState(false);
  const introductionIndex = lesson.content.findIndex((block) => block.type === "paragraph");

  const completeLesson = () => {
    try {
      onComplete();
      setSaveError(false);
    } catch {
      setSaveError(true);
    }
  };

  return (
    <article className="mx-auto max-w-3xl space-y-5">
      <header className="rounded-3xl bg-gradient-to-br from-green-600 via-emerald-600 to-teal-700 p-7 text-white shadow-lg">
        <p className="text-sm font-semibold uppercase tracking-wide text-white/80">
          {lesson.level} lesson · {lesson.order} of 18 · {lesson.minutes} min
        </p>
        <h1 className="mt-2 text-3xl font-bold tracking-tight">{lesson.title}</h1>
      </header>

      {introductionIndex >= 0 && (
        <ContentBlock
          block={lesson.content[introductionIndex]}
          index={introductionIndex}
          selectedAnswer={selectedAnswers[introductionIndex]}
          onSelectAnswer={(answer) => setSelectedAnswers((current) => ({ ...current, [introductionIndex]: answer }))}
        />
      )}

      <LearnDiagram lessonId={lesson.id} diagram={lesson.visual} />

      {lesson.content.map((block, index) => (
        index === introductionIndex ? null : (
          <ContentBlock
            key={`${lesson.id}-${index}`}
            block={block}
            index={index}
            selectedAnswer={selectedAnswers[index]}
            onSelectAnswer={(answer) => setSelectedAnswers((current) => ({ ...current, [index]: answer }))}
          />
        )
      ))}

      <aside className="rounded-2xl border border-green-200 bg-green-50 p-5" aria-labelledby={`${lesson.id}-recap`}>
        <h2 id={`${lesson.id}-recap`} className="font-semibold">Take this with you</h2>
        <p className="mt-2 leading-relaxed">{lesson.recap}</p>
      </aside>

      <section aria-labelledby="lesson-video">
        <h2 id="lesson-video" className="mb-2 text-lg font-semibold">Watch and learn more</h2>
        <VideoEmbed
          src={lesson.video.url}
          title={lesson.video.title}
          duration=""
          className="max-w-none"
          showCTA={false}
        />
      </section>

      <div className="space-y-2">
        <Button
          type="button"
          onClick={completeLesson}
          disabled={completed}
          className="w-full bg-green-600 text-white hover:bg-green-700"
        >
          <CheckCircle2 className="mr-2 h-4 w-4" />
          {completed ? "Lesson complete" : "Mark lesson complete"}
        </Button>
        {saveError && (
          <p role="alert" className="text-sm text-destructive">
            Your progress could not be saved. Please try again.
          </p>
        )}
      </div>
    </article>
  );
}
