// One flashcard in a lesson. "kind" tells us which type of card it is (like a sealed class).
export type Card =
  | { kind: "hook"; text: string } // Hook: the relatable problem line
  | { kind: "concept"; text: string } // Concept: the idea in one line
  | { kind: "flip"; question: string; answer: string } // Flip card: front = question, back = answer
  | { kind: "saythis"; dont: string; say: string } // Don't say / Say this: before and after
  | { kind: "quiz"; question: string; options: string[]; answerIndex: number } // Quiz: options + index of the right one
  | { kind: "tryit"; task: string } // Try it now: the 1-minute task
  | { kind: "recap"; text: string }; // Recap: the memory trick

// The three difficulty levels (only these 3 words are allowed, like an enum).
export type Level = "easy" | "medium" | "hard";

export type LearnDiagramKind =
  | "sequence"
  | "progression"
  | "conversation"
  | "story-arc"
  | "articulation"
  | "principles"
  | "comparison"
  | "habit-grid"
  | "spectrum"
  | "humor-filter"
  | "conflict-path"
  | "pitch-outline"
  | "integration";

export interface LearnDiagramItem {
  label: string;
  detail: string;
}

export interface LearnDiagram {
  kind: LearnDiagramKind;
  title: string;
  description: string;
  items: LearnDiagramItem[];
  sequence?: string[];
}

export interface LearnParagraphBlock {
  type: "paragraph";
  heading?: string;
  paragraphs: string[];
}

export interface LearnExampleBlock {
  type: "example";
  heading: string;
  context: string;
  lines: { speaker: string; text: string }[];
  explanation?: string;
}

export interface LearnStepsBlock {
  type: "steps";
  heading: string;
  introduction?: string;
  steps: { title: string; detail: string }[];
}

export interface LearnListBlock {
  type: "list";
  heading: string;
  introduction?: string;
  items: { title: string; detail: string }[];
}

export interface LearnPracticeBlock {
  type: "practice";
  heading: string;
  instructions: string;
  steps?: string[];
  successSignal?: string;
}

export interface LearnCheckBlock {
  type: "check";
  question: string;
  options: string[];
  answerIndex: number;
  explanation: string;
}

export interface LearnTakeawayBlock {
  type: "takeaway";
  heading: string;
  text: string;
}

export type LearnContentBlock =
  | LearnParagraphBlock
  | LearnExampleBlock
  | LearnStepsBlock
  | LearnListBlock
  | LearnPracticeBlock
  | LearnCheckBlock
  | LearnTakeawayBlock;

export type PlayLevelId =
  | "level-calm-grounded"
  | "level-build-confidence"
  | "level-1"
  | "level-2"
  | "level-3"
  | "level-4"
  | "level-5"
  | "level-6"
  | "level-7"
  | "level-8"
  | "level-9"
  | "level-10"
  | "level-11"
  | "level-12"
  | "level-clean-speech"
  | "level-steady-pace"
  | "level-pitch-command"
  | "level-full-command";

export interface LearnLesson {
  id: string;
  title: string;
  level: Level;
  order: number;
  minutes: number;
  recap: string;
  visual: LearnDiagram;
  playLevelId: PlayLevelId;
  video: { title: string; url: string };
  content: LearnContentBlock[];
}

// One flashcard lesson (like a Kotlin data class). Same style as LearnLesson.
export interface FlashLesson {
  id: string; // slug for navigation, like "tongue-twisters" (same style as learnLessons)
  title: string; // lesson name shown on the Learn page
  level: Level; // easy, medium or hard
  minutes: number; // estimated time in minutes
  cards: Card[]; // the 7 cards, in order
}