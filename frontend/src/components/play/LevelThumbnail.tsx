import type { PlayLevel } from '@/data/playLevels';
import { cn } from '@/lib/utils';

interface LevelThumbnailProps {
  level: PlayLevel;
  locked?: boolean;
  current?: boolean;
}

interface ThumbnailTone {
  bg: string;
  border: string;
  stroke: string;
  accent: string;
}

function toneFor(level: PlayLevel, locked: boolean, current: boolean): ThumbnailTone {
  if (locked) {
    return { bg: '#F5F7F6', border: '#D9E1DE', stroke: '#9DBDB0', accent: '#C3D3CD' };
  }

  if (level.level === 18) {
    return { bg: '#FAF4E8', border: '#E4D5B7', stroke: '#8A5A14', accent: '#C6A66B' };
  }

  if (current) {
    return { bg: '#EAF4EF', border: '#B9D1C7', stroke: '#0F7D63', accent: '#8FBFAE' };
  }

  if (level.difficulty <= 5) {
    return { bg: '#EEF5F1', border: '#CFE1D8', stroke: '#2E7D66', accent: '#9CC5B5' };
  }

  if (level.difficulty <= 12) {
    return { bg: '#EDF3F6', border: '#CFDEE6', stroke: '#3D6B7D', accent: '#A4BFCC' };
  }

  return { bg: '#F3F0F5', border: '#DDD5E3', stroke: '#6A5878', accent: '#BCAFC8' };
}

function ThumbnailArt({ levelId, tone }: { levelId: string; tone: ThumbnailTone }) {
  const line = {
    fill: 'none',
    stroke: tone.stroke,
    strokeWidth: 2.4,
    strokeLinecap: 'round' as const,
    strokeLinejoin: 'round' as const,
  };

  switch (levelId) {
    case 'level-calm-grounded':
      return (
        <g {...line}>
          <circle cx="40" cy="37" r="16" stroke={tone.accent} />
          <path d="M40 21a16 16 0 0 1 16 16" strokeWidth="3.2" />
          <circle cx="40" cy="21" r="2.6" fill={tone.stroke} stroke="none" />
          <path d="M22 63c5-4 9-4 14 0s9 4 14 0 8-4 10 0" stroke={tone.accent} />
        </g>
      );
    case 'level-build-confidence':
      return (
        <g {...line}>
          <path d="M17 62V51h11V41h11V31h11V21h12" />
          <path d="M51 21h11v11" stroke={tone.accent} />
          <path d="M24 22l2 5 5 2-5 2-2 5-2-5-5-2 5-2z" fill={tone.accent} stroke="none" />
        </g>
      );
    case 'level-1':
      return (
        <g {...line}>
          <path d="M18 20h44v29H42l-10 8v-8H18z" />
          <path d="M27 31c4-4 8 4 13 0s9 4 13 0" />
          <path d="M27 40c4-4 8 4 13 0s9 4 13 0" stroke={tone.accent} />
        </g>
      );
    case 'level-2':
      return (
        <g {...line}>
          <rect x="19" y="17" width="42" height="46" rx="7" />
          <path d="M28 30l3 3 5-6" />
          <path d="M28 42l3 3 5-6" />
          <path d="M28 54l3 3 5-6" />
          <path d="M42 30h10M42 42h10M42 54h7" stroke={tone.accent} />
        </g>
      );
    case 'level-3':
      return (
        <g {...line}>
          <path d="M15 19h33v21H35l-9 7v-7H15z" />
          <path d="M34 37h31v18H53l-7 6v-6H34z" stroke={tone.accent} />
          <circle cx="25" cy="29" r="1.7" fill={tone.stroke} stroke="none" />
          <circle cx="32" cy="29" r="1.7" fill={tone.stroke} stroke="none" />
          <circle cx="44" cy="46" r="1.7" fill={tone.accent} stroke="none" />
        </g>
      );
    case 'level-4':
      return (
        <g {...line}>
          <path d="M16 37c8-11 40-11 48 0-8 11-40 11-48 0z" />
          <circle cx="40" cy="37" r="6.5" />
          <circle cx="40" cy="37" r="2.5" fill={tone.stroke} stroke="none" />
          <path d="M27 58c4-6 22-6 26 0" stroke={tone.accent} />
        </g>
      );
    case 'level-5':
      return (
        <g {...line}>
          <path d="M15 40h7l5-12 6 24 6-30 6 26 6-13 5 5h9" />
          <path d="M32 19v7M48 19v7" stroke={tone.accent} />
        </g>
      );
    case 'level-6':
      return (
        <g {...line}>
          <rect x="18" y="17" width="36" height="12" rx="3" />
          <rect x="26" y="34" width="36" height="12" rx="3" stroke={tone.accent} />
          <rect x="18" y="51" width="36" height="12" rx="3" />
          <path d="M25 23h21M33 40h21M25 57h21" />
        </g>
      );
    case 'level-7':
      return (
        <g {...line}>
          <path d="M47 17c-11-4-23 4-23 15v6c0 6-4 9-8 9s-6-5-3-9" />
          <path d="M36 26c5-4 11 0 11 6 0 8-7 10-7 17" />
          <path d="M56 29c4 4 4 12 0 16M62 22c7 8 7 22 0 30" stroke={tone.accent} />
        </g>
      );
    case 'level-8':
      return (
        <g {...line}>
          <circle cx="39" cy="38" r="19" />
          <path d="M26 51L52 25" />
          <path d="M29 48c8 7 20 3 20-7" stroke={tone.accent} />
          <path d="M49 41v6h-6" stroke={tone.accent} />
        </g>
      );
    case 'level-clean-speech':
      return (
        <g {...line}>
          <circle cx="25" cy="53" r="6" />
          <circle cx="42" cy="53" r="6" stroke={tone.accent} />
          <path d="M29 48L56 17M38 48L63 27" />
          <path d="M17 27h15M17 35h10" stroke={tone.accent} />
        </g>
      );
    case 'level-steady-pace':
      return (
        <g {...line}>
          <circle cx="40" cy="39" r="19" />
          <path d="M40 27v12l8 5" />
          <path d="M24 64h32" stroke={tone.accent} />
          <path d="M31 18h18" stroke={tone.accent} />
        </g>
      );
    case 'level-9':
      return (
        <g {...line}>
          <path d="M40 24c-7-5-15-5-22-2v34c7-3 15-3 22 2 7-5 15-5 22-2V22c-7-3-15-3-22 2z" />
          <path d="M40 24v34" />
          <path d="M26 33h7M47 33h7M26 43h7M47 43h7" stroke={tone.accent} />
        </g>
      );
    case 'level-10':
      return (
        <g {...line}>
          <path d="M18 21h44v27H42l-10 8v-8H18z" />
          <path d="M31 34c2 5 16 5 18 0" />
          <circle cx="32" cy="29" r="1.8" fill={tone.stroke} stroke="none" />
          <circle cx="48" cy="29" r="1.8" fill={tone.stroke} stroke="none" />
          <path d="M25 58h6M49 58h6" stroke={tone.accent} />
        </g>
      );
    case 'level-11':
      return (
        <g {...line}>
          <path d="M40 16l18 7v15c0 12-8 20-18 24-10-4-18-12-18-24V23z" />
          <path d="M31 38h18" />
          <path d="M34 46h12" stroke={tone.accent} />
        </g>
      );
    case 'level-12':
      return (
        <g {...line}>
          <rect x="19" y="17" width="42" height="46" rx="11" />
          <path d="M43 24L32 41h8l-4 15 12-19h-8z" fill={tone.accent} stroke={tone.stroke} />
        </g>
      );
    case 'level-pitch-command':
      return (
        <g {...line}>
          <circle cx="37" cy="40" r="18" />
          <circle cx="37" cy="40" r="10" stroke={tone.accent} />
          <circle cx="37" cy="40" r="3" fill={tone.stroke} stroke="none" />
          <path d="M49 27l13-9M55 17l8 1-1 8" />
        </g>
      );
    case 'level-full-command':
      return (
        <g {...line}>
          <path d="M20 53l4-23 12 12 4-18 4 18 12-12 4 23z" />
          <path d="M20 60h40" stroke={tone.accent} />
          <path d="M40 16v6" stroke={tone.accent} />
        </g>
      );
    default:
      return (
        <g {...line}>
          <circle cx="40" cy="40" r="18" />
          <path d="M40 30v20M30 40h20" />
        </g>
      );
  }
}

export function LevelThumbnail({ level, locked = false, current = false }: LevelThumbnailProps) {
  const tone = toneFor(level, locked, current);

  return (
    <div
      className={cn(
        'relative flex h-16 w-16 shrink-0 items-center justify-center rounded-2xl border sm:h-[84px] sm:w-[84px]',
        locked && 'opacity-70'
      )}
      style={{ backgroundColor: tone.bg, borderColor: tone.border }}
    >
      <svg viewBox="0 0 80 80" className="h-12 w-12 sm:h-[56px] sm:w-[56px]" aria-hidden="true">
        <ThumbnailArt levelId={level.id} tone={tone} />
      </svg>
      <span
        className="absolute bottom-1 right-1 rounded-md border border-white/80 bg-white/95 px-1.5 py-0.5 text-[10px] font-bold leading-none shadow-sm"
        style={{ color: tone.stroke }}
      >
        {String(level.level).padStart(2, '0')}
      </span>
    </div>
  );
}
