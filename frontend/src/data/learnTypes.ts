// One flashcard in a lesson. "kind" tells us which type of card it is (like a sealed class).
export type Card =
  | { kind: "hook"; text: string } // Hook: the relatable problem line
  | { kind: "concept"; text: string } // Concept: the idea in one line
  | { kind: "flip"; question: string; answer: string } // Flip card: front = question, back = answer
  | { kind: "saythis"; mode?: "say" | "do"; dont: string; say: string } // Don't say / Say this (or Don't do / Do this): before and after
  | { kind: "voicedemo"; title: string; examples: { label: "wrong" | "right"; text: string; rate: number; pitch: number; tip: string }[] } // Voice demo: tap avatars to hear wrong vs right
  | { kind: "quiz"; question: string; options: string[]; answerIndex: number } // Quiz: options + index of the right one
  | { kind: "tryit"; task: string } // Try it now: the 1-minute task
  | { kind: "recap"; text: string }; // Recap: the memory trick

// The three difficulty levels (only these 3 words are allowed, like an enum).
export type Level = "easy" | "medium" | "hard";

// One flashcard lesson (like a Kotlin data class). Same style as LearnLesson.
export interface FlashLesson {
  id: string; // slug for navigation, like "tongue-twisters" (same style as learnLessons)
  title: string; // lesson name shown on the Learn page
  level: Level; // easy, medium or hard
  minutes: number; // estimated time in minutes
  cards: Card[]; // the 7 cards, in order
}