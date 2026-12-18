import { learnLessons } from "@/data/flashLessons";

const LAST_ACTIVE_LESSON_KEY = "learn:last-active";

export interface LearnProgress {
  done?: boolean;
  stars?: number;
  xp?: number;
}

const legacyLearnIds: Record<string, string> = {
  "seven-cs": "seven-cs-of-communication",
  "eye-contact-body-language": "eye-contact-and-body-language",
  "prep-structure": "prep-structure-your-answer",
  "storytelling-car": "storytelling-with-car",
  "posture-and-body-language": "eye-contact-and-body-language",
  "voice-energy-and-volume": "voice-3p",
  "structuring-your-thoughts": "prep-structure-your-answer",
  "cutting-filler-words": "clean-speech",
  "finding-your-pace": "steady-pace",
  "tone-and-expression": "voice-3p",
};

const parseProgress = (raw: string | null): LearnProgress | null => {
  if (!raw) return null;

  try {
    const parsed: unknown = JSON.parse(raw);
    if (typeof parsed !== "object" || parsed === null || Array.isArray(parsed)) return null;

    const record = parsed as Record<string, unknown>;
    const progress: LearnProgress = {};
    if (record.done === true) progress.done = true;
    if (typeof record.stars === "number" && Number.isFinite(record.stars)) {
      progress.stars = Math.max(0, record.stars);
    }
    if (typeof record.xp === "number" && Number.isFinite(record.xp)) {
      progress.xp = Math.max(0, record.xp);
    }
    return progress;
  } catch {
    return null;
  }
};

const mergeProgress = (records: LearnProgress[]): LearnProgress => {
  const merged: LearnProgress = { done: records.some((record) => record.done === true) };
  const stars = records.flatMap((record) => record.stars === undefined ? [] : [record.stars]);
  const xp = records.flatMap((record) => record.xp === undefined ? [] : [record.xp]);
  if (stars.length > 0) merged.stars = Math.max(...stars);
  if (xp.length > 0) merged.xp = Math.max(...xp);
  return merged;
};

export const getCanonicalLearnLessonId = (id: string): string | null => {
  const canonicalId = learnLessons.find((lesson) => lesson.id === id)?.id ?? legacyLearnIds[id];
  return canonicalId && learnLessons.some((lesson) => lesson.id === canonicalId) ? canonicalId : null;
};

export const loadLearnProgress = (): Record<string, LearnProgress> => {
  const progress: Record<string, LearnProgress> = {};
  let storage: Storage;

  try {
    storage = window.localStorage;
  } catch (error) {
    console.error("Unable to read Learn progress storage.", error);
    return progress;
  }

  for (const lesson of learnLessons) {
    const legacyIds = Object.entries(legacyLearnIds)
      .filter(([, canonicalId]) => canonicalId === lesson.id)
      .map(([legacyId]) => legacyId);
    const records = [lesson.id, ...legacyIds]
      .map((id) => {
        try {
          return parseProgress(storage.getItem(`learn:${id}`));
        } catch (error) {
          console.error(`Unable to read Learn progress for "${id}".`, error);
          return null;
        }
      })
      .filter((record): record is LearnProgress => record !== null);

    if (records.length === 0) continue;
    progress[lesson.id] = mergeProgress(records);

    if (legacyIds.length === 0) continue;
    try {
      storage.setItem(`learn:${lesson.id}`, JSON.stringify(progress[lesson.id]));
      legacyIds.forEach((legacyId) => storage.removeItem(`learn:${legacyId}`));
    } catch (error) {
      console.error(`Unable to migrate Learn progress for "${lesson.id}".`, error);
    }
  }

  return progress;
};

export const saveLearnProgress = (lessonId: string, value: LearnProgress): void => {
  if (!learnLessons.some((lesson) => lesson.id === lessonId)) {
    throw new Error(`Unknown canonical Learn lesson: ${lessonId}`);
  }

  window.localStorage.setItem(`learn:${lessonId}`, JSON.stringify(value));
};

export const loadLastActiveLearnLessonId = (): string | null => {
  let storedId: string | null;
  try {
    storedId = window.localStorage.getItem(LAST_ACTIVE_LESSON_KEY);
  } catch (error) {
    console.error("Unable to read the last active Learn lesson.", error);
    return null;
  }

  if (!storedId) return null;
  const canonicalId = getCanonicalLearnLessonId(storedId);
  if (!canonicalId) return null;

  if (canonicalId !== storedId) {
    try {
      window.localStorage.setItem(LAST_ACTIVE_LESSON_KEY, canonicalId);
    } catch (error) {
      console.error("Unable to migrate the last active Learn lesson.", error);
    }
  }

  return canonicalId;
};

export const saveLastActiveLearnLessonId = (lessonId: string): void => {
  if (!learnLessons.some((lesson) => lesson.id === lessonId)) {
    throw new Error(`Unknown canonical Learn lesson: ${lessonId}`);
  }

  try {
    window.localStorage.setItem(LAST_ACTIVE_LESSON_KEY, lessonId);
  } catch (error) {
    console.error("Unable to save the last active Learn lesson.", error);
  }
};
