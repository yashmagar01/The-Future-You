import { ArrowDown, ArrowRight, Check, Filter, RotateCw } from "lucide-react";
import type { LearnDiagram as LearnDiagramData } from "@/data/learnTypes";

interface LearnDiagramProps {
  lessonId: string;
  diagram: LearnDiagramData;
}

function DiagramItem({
  label,
  detail,
  index,
  emphasized = false,
}: {
  label: string;
  detail: string;
  index: number;
  emphasized?: boolean;
}) {
  return (
    <div className={`min-w-0 flex-1 rounded-xl border p-4 ${emphasized ? "border-green-300 bg-green-50" : "bg-background"}`}>
      <div className="mb-2 flex items-center gap-2">
        <span className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-sm font-bold ${emphasized ? "bg-green-600 text-white" : "bg-muted text-foreground"}`}>
          {index + 1}
        </span>
        <h3 className="font-semibold leading-tight">{label}</h3>
      </div>
      <p className="text-sm leading-relaxed text-muted-foreground">{detail}</p>
    </div>
  );
}

function FlowItems({ diagram, progression = false }: { diagram: LearnDiagramData; progression?: boolean }) {
  return (
    <div className="flex flex-col items-stretch gap-2 sm:flex-row sm:items-stretch sm:gap-3">
      {diagram.items.map((item, index) => (
        <div key={`${item.label}-${index}`} className="flex min-w-0 flex-1 flex-col items-stretch gap-2 sm:flex-row sm:items-center sm:gap-3">
          <DiagramItem
            label={item.label}
            detail={item.detail}
            index={index}
            emphasized={progression && index === diagram.items.length - 1}
          />
          {index < diagram.items.length - 1 && (
            <>
              <ArrowDown className="mx-auto h-4 w-4 shrink-0 text-green-700 sm:hidden" aria-hidden="true" />
              <ArrowRight className="hidden h-4 w-4 shrink-0 text-green-700 sm:block" aria-hidden="true" />
            </>
          )}
        </div>
      ))}
    </div>
  );
}

function ArticulationDiagram({ diagram }: { diagram: LearnDiagramData }) {
  const sequence = diagram.sequence ?? [];

  return (
    <div className="grid gap-5 md:grid-cols-[minmax(0,0.8fr)_minmax(0,1.2fr)]">
      <div className="flex flex-col items-center justify-center rounded-2xl bg-rose-50 p-5">
        <svg viewBox="0 0 220 150" className="w-full max-w-[220px]" aria-hidden="true">
          <path d="M25 67 Q110 8 195 67 Q110 126 25 67Z" fill="#fda4af" stroke="#9f1239" strokeWidth="4" />
          <path d="M39 67 Q110 30 181 67 Q110 104 39 67Z" fill="#4c0519" />
          <path d="M60 76 Q110 55 160 76 Q137 112 83 105 Q68 97 60 76Z" fill="#fb7185" stroke="#be123c" strokeWidth="3" />
          <path d="M32 67 Q110 124 188 67" fill="none" stroke="#881337" strokeWidth="4" strokeLinecap="round" />
        </svg>
        <p className="mt-2 text-center text-xs font-medium text-rose-900">A simple view of the mouth shaping speech sounds</p>
      </div>
      <div className="grid gap-3">
        {diagram.items.map((item, index) => (
          <DiagramItem key={item.label} label={item.label} detail={item.detail} index={index} />
        ))}
      </div>
      {diagram.sequence && (
        <div className="md:col-span-2">
          <p className="mb-2 text-sm font-semibold">Practice progression</p>
          <div className="flex flex-wrap items-center gap-2">
            {sequence.map((step, index) => (
              <span key={step} className="inline-flex items-center gap-2">
                <span className="rounded-full bg-rose-100 px-3 py-1.5 text-sm font-medium text-rose-900">{step}</span>
                {index < sequence.length - 1 && <ArrowRight className="h-4 w-4 text-rose-700" aria-hidden="true" />}
              </span>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

function ConversationDiagram({ diagram }: { diagram: LearnDiagramData }) {
  return (
    <div className="mx-auto max-w-2xl space-y-3">
      {diagram.items.map((item, index) => (
        <div key={item.label} className={`flex ${index % 2 === 0 ? "justify-start" : "justify-end"}`}>
          <div className={`max-w-[90%] rounded-2xl border p-4 sm:max-w-[80%] ${
            index % 2 === 0
              ? "rounded-bl-sm border-sky-200 bg-sky-50"
              : "rounded-br-sm border-emerald-200 bg-emerald-50"
          }`}>
            <p className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
              {index % 2 === 0 ? "You" : "The other person"} · {item.label}
            </p>
            <p className="mt-1 leading-relaxed">{item.detail}</p>
          </div>
        </div>
      ))}
    </div>
  );
}

function StoryArcDiagram({ diagram }: { diagram: LearnDiagramData }) {
  return (
    <div className="relative grid gap-3 md:grid-cols-3 md:items-end">
      <svg viewBox="0 0 600 150" className="pointer-events-none absolute inset-x-0 top-0 hidden h-24 w-full md:block" aria-hidden="true">
        <path d="M25 130 C170 120 255 65 330 55 S470 28 575 12" fill="none" stroke="#10b981" strokeWidth="5" strokeLinecap="round" />
      </svg>
      {diagram.items.map((item, index) => (
        <div key={item.label} className={`relative rounded-2xl border p-4 ${
          index === 0 ? "border-sky-200 bg-sky-50 md:mb-1" : index === 1 ? "border-amber-200 bg-amber-50 md:mb-7" : "border-green-300 bg-green-50 md:mb-12"
        }`}>
          <p className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">Part {index + 1}</p>
          <h3 className="mt-1 font-bold">{item.label}</h3>
          <p className="mt-2 text-sm leading-relaxed text-muted-foreground">{item.detail}</p>
        </div>
      ))}
    </div>
  );
}

function ConflictPathDiagram({ diagram }: { diagram: LearnDiagramData }) {
  const stageStyles = [
    "border-rose-200 bg-rose-50",
    "border-amber-200 bg-amber-50",
    "border-sky-200 bg-sky-50",
    "border-green-300 bg-green-50",
  ];

  return (
    <div className="mx-auto max-w-2xl">
      {diagram.items.map((item, index) => (
        <div key={item.label} className="flex flex-col items-center">
          <div className={`w-full rounded-xl border p-4 ${stageStyles[index % stageStyles.length]}`}>
            <div className="flex items-start gap-3">
              <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-white text-sm font-bold">
                {index + 1}
              </span>
              <div>
                <h3 className="font-semibold">{item.label}</h3>
                <p className="mt-1 text-sm leading-relaxed text-muted-foreground">{item.detail}</p>
              </div>
            </div>
          </div>
          {index < diagram.items.length - 1 && <ArrowDown className="my-2 h-4 w-4 text-muted-foreground" aria-hidden="true" />}
        </div>
      ))}
    </div>
  );
}

function PitchOutlineDiagram({ diagram }: { diagram: LearnDiagramData }) {
  return (
    <div className="rounded-2xl border border-sky-200 bg-gradient-to-br from-sky-50 to-white p-4 sm:p-6">
      <div className="mb-4 flex items-center justify-between border-b border-sky-200 pb-3">
        <p className="font-semibold">Your short introduction</p>
        <span className="rounded-full bg-sky-100 px-3 py-1 text-xs font-semibold text-sky-900">Tailor it to the listener</span>
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        {diagram.items.map((item, index) => (
          <DiagramItem
            key={item.label}
            label={item.label}
            detail={item.detail}
            index={index}
            emphasized={index === diagram.items.length - 1}
          />
        ))}
      </div>
    </div>
  );
}

export function LearnDiagram({ lessonId, diagram }: LearnDiagramProps) {
  const titleId = `${lessonId}-diagram-title`;
  const descriptionId = `${lessonId}-diagram-description`;

  return (
    <figure
      className="overflow-hidden rounded-2xl border bg-card p-5 shadow-sm sm:p-6"
      aria-labelledby={titleId}
      aria-describedby={descriptionId}
    >
      <figcaption className="mb-5">
        <p className="text-xs font-semibold uppercase tracking-wide text-green-700">Lesson visual</p>
        <h2 id={titleId} className="mt-1 text-lg font-bold">{diagram.title}</h2>
        <p id={descriptionId} className="mt-1 max-w-3xl text-sm leading-relaxed text-muted-foreground">
          {diagram.description}
        </p>
      </figcaption>

      {diagram.kind === "articulation" ? (
        <ArticulationDiagram diagram={diagram} />
      ) : diagram.kind === "conversation" ? (
        <ConversationDiagram diagram={diagram} />
      ) : diagram.kind === "story-arc" ? (
        <StoryArcDiagram diagram={diagram} />
      ) : diagram.kind === "conflict-path" ? (
        <ConflictPathDiagram diagram={diagram} />
      ) : diagram.kind === "pitch-outline" ? (
        <PitchOutlineDiagram diagram={diagram} />
      ) : diagram.kind === "sequence" || diagram.kind === "progression" ? (
        <FlowItems diagram={diagram} progression={diagram.kind === "progression"} />
      ) : diagram.kind === "comparison" ? (
        <div className="grid gap-3 md:grid-cols-2">
          {diagram.items.map((item, index) => (
            <DiagramItem key={item.label} label={item.label} detail={item.detail} index={index} emphasized={index === 0} />
          ))}
        </div>
      ) : diagram.kind === "spectrum" ? (
        <div className="grid gap-3 md:grid-cols-3">
          {diagram.items.map((item, index) => (
            <DiagramItem key={item.label} label={item.label} detail={item.detail} index={index} emphasized={index === 1} />
          ))}
        </div>
      ) : diagram.kind === "habit-grid" ? (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {diagram.items.map((item, index) => (
            <div key={item.label} className="rounded-xl border border-rose-200 bg-rose-50/50 p-4">
              <div className="flex items-start gap-2">
                <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-rose-100 text-sm font-bold text-rose-900">
                  {index + 1}
                </span>
                <h3 className="font-semibold leading-tight">{item.label}</h3>
              </div>
              <p className="mt-3 text-xs font-semibold uppercase tracking-wide text-emerald-800">Try instead</p>
              <p className="mt-1 text-sm leading-relaxed text-muted-foreground">{item.detail}</p>
            </div>
          ))}
        </div>
      ) : diagram.kind === "humor-filter" ? (
        <div className="grid gap-3 sm:grid-cols-3">
          {diagram.items.map((item, index) => (
            <div key={item.label} className="relative">
              <div className="mb-2 flex items-center gap-2 text-amber-800">
                {index === 0 ? <Filter className="h-4 w-4" aria-hidden="true" /> : <Check className="h-4 w-4" aria-hidden="true" />}
                <span className="text-xs font-semibold uppercase tracking-wide">Check {index + 1}</span>
              </div>
              <DiagramItem label={item.label} detail={item.detail} index={index} />
            </div>
          ))}
        </div>
      ) : diagram.kind === "integration" ? (
        <div className="grid gap-3 sm:grid-cols-2">
          {diagram.items.map((item, index) => (
            <DiagramItem key={item.label} label={item.label} detail={item.detail} index={index} emphasized={index === 0} />
          ))}
          <div className="flex items-center justify-center gap-2 rounded-xl bg-green-700 p-3 text-center font-semibold text-white sm:col-span-2">
            <span>One clear, responsive conversation</span>
            <RotateCw className="h-4 w-4" aria-hidden="true" />
          </div>
        </div>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {diagram.items.map((item, index) => (
            <DiagramItem key={item.label} label={item.label} detail={item.detail} index={index} />
          ))}
        </div>
      )}
    </figure>
  );
}
