// Load all 18 flashcard lessons from the canonical shared-content adapter instead of duplicating lesson arrays here.
import { sharedFlashLessons, getFlashLessonById, resolveCanonicalLearnId } from '@/lib/shared-content';

// Keep the exported list in original flashcard authoring order for Learn.tsx and FlashLessonPage.tsx.
export const flashLessons = sharedFlashLessons;

// Export canonical lookup helpers so pages and tests resolve both new and legacy lesson slugs uniformly.
export { getFlashLessonById, resolveCanonicalLearnId };
