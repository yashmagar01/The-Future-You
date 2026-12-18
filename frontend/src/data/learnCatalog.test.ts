import { beforeEach, describe, expect, it } from "vitest";
import { learnLessons } from "./flashLessons";
import { learnLessons as legacyPlayLessons } from "./learnLessons";
import type { LearnContentBlock, PlayLevelId } from "./learnTypes";
import {
  getCanonicalLearnLessonId,
  loadLastActiveLearnLessonId,
  loadLearnProgress,
  saveLastActiveLearnLessonId,
} from "./learnProgress";
import { PLAY_LEVELS } from "./playLevels";

const expectedLessons = [
  ["calm-and-grounded", "Calm & Grounded", "easy"],
  ["build-your-confidence", "Build Your Confidence", "easy"],
  ["tongue-twisters", "Tongue Twisters (Articulation Warm-up)", "easy"],
  ["seven-cs-of-communication", "The 7 Cs of Communication", "easy"],
  ["starting-a-conversation", "Starting a Conversation", "easy"],
  ["eye-contact-and-body-language", "Eye Contact & Body Language", "medium"],
  ["voice-3p", "Voice 3P: Pitch, Pace, Pause", "medium"],
  ["prep-structure-your-answer", "PREP: Structure Your Answer", "medium"],
  ["listen-like-a-pro", "Listen Like a Pro", "medium"],
  ["five-habits-to-stop", "Five Habits to Stop", "medium"],
  ["clean-speech", "Clean Speech", "medium"],
  ["steady-pace", "Steady Pace", "medium"],
  ["storytelling-with-car", "Storytelling with CAR", "hard"],
  ["using-humor", "Using Humor", "hard"],
  ["staying-calm-in-conflict", "Staying Calm in Conflict", "hard"],
  ["thinking-fast-under-pressure", "Thinking Fast Under Pressure", "hard"],
  ["pitch-command", "Pitch Command", "hard"],
  ["full-command", "Full Command", "hard"],
] as const;

const verifiedPlayMappings: Record<string, PlayLevelId> = {
  "calm-and-grounded": "level-calm-grounded",
  "build-your-confidence": "level-build-confidence",
  "tongue-twisters": "level-1",
  "seven-cs-of-communication": "level-2",
  "starting-a-conversation": "level-3",
  "eye-contact-and-body-language": "level-4",
  "voice-3p": "level-5",
  "prep-structure-your-answer": "level-6",
  "listen-like-a-pro": "level-7",
  "five-habits-to-stop": "level-8",
  "clean-speech": "level-clean-speech",
  "steady-pace": "level-steady-pace",
  "storytelling-with-car": "level-9",
  "using-humor": "level-10",
  "staying-calm-in-conflict": "level-11",
  "thinking-fast-under-pressure": "level-12",
  "pitch-command": "level-pitch-command",
  "full-command": "level-full-command",
};

const expectedVideoUrls: Record<string, string> = {
  "calm-and-grounded": "https://www.youtube.com/watch?v=D5omDOJfcoY",
  "build-your-confidence": "https://www.youtube.com/watch?v=fhOCdGrbwsg",
  "tongue-twisters": "https://www.youtube.com/watch?v=-6Rj_svD3bQ",
  "seven-cs-of-communication": "https://www.youtube.com/watch?v=cUMVeF7GxIY",
  "starting-a-conversation": "https://www.youtube.com/watch?v=QRK0wLJ5bvY",
  "eye-contact-and-body-language": "https://www.youtube.com/watch?v=nICYT1foSqE",
  "voice-3p": "https://www.youtube.com/watch?v=uMiIGhqm1SM",
  "prep-structure-your-answer": "https://www.youtube.com/watch?v=2zvvQj9ezWg",
  "listen-like-a-pro": "https://www.youtube.com/watch?v=7wUCyjiyXdg",
  "five-habits-to-stop": "https://www.youtube.com/watch?v=nFQ-fSV10n0",
  "clean-speech": "https://www.youtube.com/watch?v=dowT-JGKQP0",
  "steady-pace": "https://www.youtube.com/watch?v=zgjazpnyzYY",
  "storytelling-with-car": "https://www.youtube.com/watch?v=eRbfSU4NdzQ",
  "using-humor": "https://www.youtube.com/watch?v=UWyuDO_Ouvs",
  "staying-calm-in-conflict": "https://www.youtube.com/watch?v=OntE3tCaUR0",
  "thinking-fast-under-pressure": "https://www.youtube.com/watch?v=Bhn71mwOjsA",
  "pitch-command": "https://www.youtube.com/watch?v=Qncmc-yx3gI",
  "full-command": "https://www.youtube.com/watch?v=5dP-ewagZNQ",
};

const getBlockText = (block: LearnContentBlock): string => {
  switch (block.type) {
    case "paragraph":
      return block.paragraphs.join(" ");
    case "example":
      return [block.context, ...block.lines.map((line) => line.text), block.explanation].filter(Boolean).join(" ");
    case "steps":
      return [block.introduction, ...block.steps.flatMap((step) => [step.title, step.detail])].filter(Boolean).join(" ");
    case "list":
      return [block.introduction, ...block.items.flatMap((item) => [item.title, item.detail])].filter(Boolean).join(" ");
    case "practice":
      return [block.instructions, ...block.steps ?? [], block.successSignal].filter(Boolean).join(" ");
    case "check":
      return [block.question, ...block.options, block.explanation].join(" ");
    case "takeaway":
      return `${block.heading} ${block.text}`;
  }
};

describe("canonical Learn curriculum", () => {
  it("contains exactly the approved lessons, titles, difficulty counts, and order", () => {
    expect(learnLessons.map(({ id, title, level }) => [id, title, level])).toEqual(expectedLessons);
    expect(new Set(learnLessons.map((lesson) => lesson.id)).size).toBe(18);
    expect(learnLessons.filter((lesson) => lesson.level === "easy")).toHaveLength(5);
    expect(learnLessons.filter((lesson) => lesson.level === "medium")).toHaveLength(7);
    expect(learnLessons.filter((lesson) => lesson.level === "hard")).toHaveLength(6);
  });

  it("contains substantive lesson material and one verified video per lesson", () => {
    for (const lesson of learnLessons) {
      expect(lesson.content.length).toBeGreaterThanOrEqual(4);
      expect(lesson.content.map(getBlockText).join(" ").length).toBeGreaterThan(900);
      expect(lesson.recap.trim().length).toBeGreaterThan(20);
      expect(lesson.video.url).toMatch(/^https:\/\/www\.youtube\.com\/watch\?v=/);
      expect(lesson.video.title.trim().length).toBeGreaterThan(0);
      expect(lesson.order).toBeGreaterThan(0);
    }
  });

  it("uses the approved video metadata and preserves the other lesson URLs", () => {
    const expectedTitles: Record<string, string> = {
      "prep-structure-your-answer": "The PREP Framework: How To Communicate Confidently In Any Situation!",
      "listen-like-a-pro": "Active Listening Skills",
      "thinking-fast-under-pressure": "How to Answer ANY Question (Even If You Don't Know The Answer!)",
    };

    expect(Object.keys(expectedVideoUrls)).toHaveLength(18);
    for (const [lessonId, videoUrl] of Object.entries(expectedVideoUrls)) {
      expect(learnLessons.find((lesson) => lesson.id === lessonId)?.video.url).toBe(videoUrl);
    }
    for (const [lessonId, title] of Object.entries(expectedTitles)) {
      expect(learnLessons.find((lesson) => lesson.id === lessonId)?.video.title).toBe(title);
    }
  });

  it("provides a distinct, descriptive visual for every lesson", () => {
    expect(new Set(learnLessons.map((lesson) => lesson.visual.title)).size).toBe(18);

    for (const lesson of learnLessons) {
      expect(lesson.visual.title.trim().length).toBeGreaterThan(0);
      expect(lesson.visual.description.trim().length).toBeGreaterThan(30);
      expect(lesson.visual.items.length).toBeGreaterThanOrEqual(2);
    }
  });

  it("keeps the Clean Speech and CAR visuals aligned with their lesson concepts", () => {
    const cleanSpeech = learnLessons.find((lesson) => lesson.id === "clean-speech");
    const storytelling = learnLessons.find((lesson) => lesson.id === "storytelling-with-car");
    const listening = learnLessons.find((lesson) => lesson.id === "listen-like-a-pro");

    expect(cleanSpeech?.recap).toContain("Notice fillers");
    expect(cleanSpeech?.visual.items.map((item) => item.label)).toEqual([
      "Notice filler words",
      "Pause",
      "Complete the thought",
      "Continue naturally",
    ]);
    expect(storytelling?.visual.items[0].label).toBe("Conflict");
    expect(listening?.visual.kind).toBe("sequence");
    expect(listening?.visual.description).toContain("listen again");
  });

  it("maps every lesson to its verified Play level", () => {
    expect(Object.keys(verifiedPlayMappings)).toHaveLength(18);
    const playLevelIds = learnLessons.map((lesson) => lesson.playLevelId);

    for (const lesson of learnLessons) {
      expect(lesson.playLevelId).toBe(verifiedPlayMappings[lesson.id]);
      expect(PLAY_LEVELS.some((level) => level.id === lesson.playLevelId)).toBe(true);
    }
    expect(new Set(playLevelIds).size).toBe(18);
    expect(playLevelIds).toEqual(legacyPlayLessons.map((lesson) => lesson.playLevelId));
  });
});

describe("Learn progress identity migration", () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it("maps old route IDs to one canonical lesson ID", () => {
    expect(getCanonicalLearnLessonId("seven-cs")).toBe("seven-cs-of-communication");
    expect(getCanonicalLearnLessonId("structuring-your-thoughts")).toBe("prep-structure-your-answer");
    expect(getCanonicalLearnLessonId("cutting-filler-words")).toBe("clean-speech");
    expect(getCanonicalLearnLessonId("tone-and-expression")).toBe("voice-3p");
    expect(getCanonicalLearnLessonId("not-a-lesson")).toBeNull();
  });

  it("merges legacy progress into canonical storage once without exposing obsolete IDs", () => {
    localStorage.setItem("learn:seven-cs", JSON.stringify({ done: true, stars: 2, xp: 20 }));
    localStorage.setItem("learn:seven-cs-of-communication", JSON.stringify({ stars: 3, xp: 10 }));
    localStorage.setItem("learn:structuring-your-thoughts", JSON.stringify({ done: true, stars: 1, xp: 10 }));
    localStorage.setItem("learn:prep-structure", JSON.stringify({ done: true, stars: 3, xp: 30 }));
    localStorage.setItem("learn:cutting-filler-words", JSON.stringify({ done: true, stars: 2, xp: 20 }));
    localStorage.setItem("learn:tone-and-expression", JSON.stringify({ done: true, stars: 3, xp: 30 }));
    localStorage.setItem("learn:obsolete-lesson", JSON.stringify({ done: true }));

    const migrated = loadLearnProgress();
    expect(migrated).toEqual({
      "seven-cs-of-communication": { done: true, stars: 3, xp: 20 },
      "prep-structure-your-answer": { done: true, stars: 3, xp: 30 },
      "clean-speech": { done: true, stars: 2, xp: 20 },
      "voice-3p": { done: true, stars: 3, xp: 30 },
    });
    expect(localStorage.getItem("learn:seven-cs")).toBeNull();
    expect(localStorage.getItem("learn:structuring-your-thoughts")).toBeNull();
    expect(localStorage.getItem("learn:prep-structure")).toBeNull();
    expect(localStorage.getItem("learn:cutting-filler-words")).toBeNull();
    expect(localStorage.getItem("learn:tone-and-expression")).toBeNull();
    expect(JSON.parse(localStorage.getItem("learn:seven-cs-of-communication") ?? "{}")).toEqual({
      done: true,
      stars: 3,
      xp: 20,
    });
    expect(loadLearnProgress()).toEqual(migrated);
    expect(loadLearnProgress()).not.toHaveProperty("obsolete-lesson");
    expect(migrated).not.toHaveProperty("five-habits-to-stop");
    expect(migrated).not.toHaveProperty("using-humor");
  });

  it("persists the last active lesson using its canonical ID", () => {
    localStorage.setItem("learn:last-active", "seven-cs");
    expect(loadLastActiveLearnLessonId()).toBe("seven-cs-of-communication");
    expect(localStorage.getItem("learn:last-active")).toBe("seven-cs-of-communication");

    saveLastActiveLearnLessonId("voice-3p");
    expect(loadLastActiveLearnLessonId()).toBe("voice-3p");
    expect(() => saveLastActiveLearnLessonId("obsolete-lesson")).toThrow("Unknown canonical Learn lesson");
  });
});
