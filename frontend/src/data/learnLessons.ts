// Re-export the 18-lesson ladder view built from the canonical shared-content catalog.
import { sharedLearnLessons } from '@/lib/shared-content';

// Preserve the LearnTopic and LearnStage types for existing pages and components.
export type { LearnTopic, LearnStage, LearnLesson } from '@/lib/shared-content/types';

// Export the 18 lessons ordered 1..18 to align with PLAY_LEVELS and existing route links.
export const learnLessons = sharedLearnLessons;
