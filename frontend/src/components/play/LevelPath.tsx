import { useEffect, useState } from 'react';

import { motion } from 'framer-motion';
import { Lock, Play, Search, X } from 'lucide-react';

import { LevelThumbnail } from './LevelThumbnail';

import {
  PLAY_LEVELS,
  getLevelStatus,
  type PlayLevel,
  formatTaskDuration,
} from '@/data/playLevels';
import { usePlay } from '@/contexts/PlayContext';
import { cn } from '@/lib/utils';
import { useToast } from '@/hooks/use-toast';
import { analytics } from '@/lib/analytics';

interface LevelPathProps {
  onSelectLevel: (level: PlayLevel) => void;
}

// Layout constants from the design spec.
const GAP = 220;
const DEFAULT_NODE_XS = [90, 250];
const DEFAULT_PATH_WIDTH = 340;
const NODE_RADIUS = 44;
const BASE_SEGMENT_WIDTH = 26;
const MAIN_SEGMENT_WIDTH = 10;
const FLOW_SEGMENT_WIDTH = 4;
const CARD_HEIGHT = 132;

type Point = { x: number; y: number };

// Convert two node points into the cubic-bezier path data.
function segmentPathD(a: Point, b: Point): string {
  return `M ${a.x} ${a.y} C ${a.x} ${a.y + 120}, ${b.x} ${b.y - 120}, ${b.x} ${b.y}`;
}

function cubicPoint(a: Point, b: Point, t: number): Point {
  const c1 = { x: a.x, y: a.y + 120 };
  const c2 = { x: b.x, y: b.y - 120 };
  const mt = 1 - t;
  return {
    x: mt * mt * mt * a.x + 3 * mt * mt * t * c1.x + 3 * mt * t * t * c2.x + t * t * t * b.x,
    y: mt * mt * mt * a.y + 3 * mt * mt * t * c1.y + 3 * mt * t * t * c2.y + t * t * t * b.y,
  };
}

// Track the viewport width so the path geometry can adapt below 700px.
function useViewportWidth() {
  const [width, setWidth] = useState(() => (typeof window === 'undefined' ? 1024 : window.innerWidth));
  useEffect(() => {
    const onResize = () => setWidth(window.innerWidth);
    window.addEventListener('resize', onResize);
    return () => window.removeEventListener('resize', onResize);
  }, []);
  return width;
}

function getLevelTier(category: string): string {
  const prefix = category.split('-')[0]?.trim();
  return prefix || 'Other';
}

export function LevelPath({ onSelectLevel }: LevelPathProps) {
  const { progress } = usePlay();
  const { toast } = useToast();
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('All');

  const categories = ['All', ...Array.from(new Set(PLAY_LEVELS.map((l) => getLevelTier(l.category))))];
  const normalizedQuery = searchQuery.trim().toLowerCase();
  const filteredLevels = PLAY_LEVELS.filter((level) => {
    const matchesCategory = selectedCategory === 'All' || getLevelTier(level.category) === selectedCategory;
    const matchesQuery =
      !normalizedQuery ||
      level.title.toLowerCase().includes(normalizedQuery) ||
      level.tagline.toLowerCase().includes(normalizedQuery) ||
      level.category.toLowerCase().includes(normalizedQuery) ||
      level.game.label.toLowerCase().includes(normalizedQuery) ||
      `level ${level.level}`.includes(normalizedQuery) ||
      String(level.level) === normalizedQuery;
    return matchesCategory && matchesQuery;
  });
  const isFiltering = normalizedQuery.length > 0 || selectedCategory !== 'All';

  const handleClick = (level: PlayLevel, status: string) => {
    if (status === 'locked') {
      toast({
        title: 'Level locked',
        description: `Clear the previous level with ${level.unlockAfterScore}+ to unlock this one.`,
      });
      analytics.track('play_level_locked', { level: level.level, title: level.title });
      return;
    }
    onSelectLevel(level);
  };

  // Winding S-shaped path: node x alternates left/right, y runs top to bottom.
  const viewportWidth = useViewportWidth();
  const isMobile = viewportWidth < 700;
  const nodeXS = isMobile ? [40, 100] : DEFAULT_NODE_XS;
  const pathWidth = isMobile ? 140 : DEFAULT_PATH_WIDTH;
  const nodePoints = Array.from({ length: filteredLevels.length }, (_, i) => ({
    x: nodeXS[i % nodeXS.length],
    y: 110 + i * GAP,
  }));
  const totalHeight = Math.max(filteredLevels.length * GAP, 0);
  const segmentPaths = Array.from({ length: Math.max(nodePoints.length - 1, 0) }, (_, i) => ({
    i,
    d: segmentPathD(nodePoints[i], nodePoints[i + 1]),
    a: nodePoints[i],
    b: nodePoints[i + 1],
  }));

  return (
    <div className="space-y-4">
      {/* Search & Category Filter */}
      <div className="rounded-2xl border border-[#C6D8D0] bg-white/95 p-3.5 shadow-sm dark:border-border dark:bg-card">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="relative flex-1">
            <Search
              className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-primary"
              aria-hidden="true"
            />
            <input
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search 18 topics (e.g. Humor, Pace, Confidence)..."
              aria-label="Search Play topics"
              className="h-10 w-full rounded-full border border-[#C6D8D0] bg-[#F2F7F4] pl-10 pr-9 text-sm text-foreground placeholder:text-muted-foreground focus:border-primary focus:bg-white focus:outline-none focus:ring-2 focus:ring-primary/20 dark:border-border dark:bg-muted dark:focus:bg-card"
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                aria-label="Clear topic search"
                className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-full p-1 text-muted-foreground hover:bg-muted hover:text-foreground"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Filter topics by level">
            {categories.map((cat) => {
              const count =
                cat === 'All'
                  ? PLAY_LEVELS.length
                  : PLAY_LEVELS.filter((l) => getLevelTier(l.category) === cat).length;
              const selected = selectedCategory === cat;
              return (
                <button
                  key={cat}
                  type="button"
                  onClick={() => setSelectedCategory(cat)}
                  aria-pressed={selected}
                  className={cn(
                    'rounded-full border px-3 py-1.5 text-xs font-semibold transition-colors',
                    selected
                      ? 'border-primary bg-primary text-primary-foreground shadow-sm'
                      : 'border-[#C6D8D0] bg-[#F2F7F4] text-foreground hover:border-primary/50 hover:bg-[#E2F3EC] dark:border-border dark:bg-muted'
                  )}
                >
                  {cat} ({count})
                </button>
              );
            })}
          </div>
        </div>

        {isFiltering && (
          <div className="mt-2.5 flex items-center justify-between border-t border-border/60 pt-2 text-xs">
            <span className="text-muted-foreground">
              Showing {filteredLevels.length} of {PLAY_LEVELS.length} topics
            </span>
            <button
              type="button"
              onClick={() => {
                setSearchQuery('');
                setSelectedCategory('All');
              }}
              className="font-semibold text-primary hover:underline"
            >
              Show all topics
            </button>
          </div>
        )}
      </div>

      {filteredLevels.length === 0 ? (
        <div className="rounded-2xl border border-[#C6D8D0] bg-white p-10 text-center shadow-sm dark:border-border dark:bg-card">
          <p className="text-base font-semibold text-foreground">No matching topics</p>
          <p className="mt-1 text-sm text-muted-foreground">
            {searchQuery.trim()
              ? `No Play level matches "${searchQuery.trim()}". Try another keyword or show all topics.`
              : 'No Play levels found in this category.'}
          </p>
          <button
            type="button"
            onClick={() => {
              setSearchQuery('');
              setSelectedCategory('All');
            }}
            className="mt-4 rounded-full bg-primary px-5 py-2 text-sm font-semibold text-primary-foreground hover:bg-primary/90"
          >
            Show all topics
          </button>
        </div>
      ) : (
        <div className="relative" style={{ height: totalHeight }}>
      {/* Path area */}
      <div
        className="absolute left-0 top-0"
        style={{ width: pathWidth, height: totalHeight }}
      >
        <svg
          className="h-full w-full"
          viewBox={`0 0 ${pathWidth} ${totalHeight}`}
          preserveAspectRatio="none"
          aria-hidden="true"
        >
          <defs>
            <filter id="level-node-shadow" x="-20%" y="-20%" width="140%" height="160%">
              <feDropShadow dx="0" dy="4" stdDeviation="4" floodColor="#103B30" floodOpacity="0.18" />
            </filter>
          </defs>

          {segmentPaths.map(({ i, d }) => {
            const status = getLevelStatus(filteredLevels[i], progress).status;
            const isCompleted = status === 'completed';
            const mainStroke = isCompleted ? '#0F7D63' : '#8FB3A3';
            return (
              <g key={`seg-${i}`}>
                <path
                  d={d}
                  fill="none"
                  stroke="#F7FBF9"
                  strokeWidth={BASE_SEGMENT_WIDTH}
                  strokeLinecap="round"
                />
                <path
                  d={d}
                  fill="none"
                  stroke={mainStroke}
                  strokeWidth={MAIN_SEGMENT_WIDTH}
                  strokeLinecap="round"
                  opacity={isCompleted ? 1 : 0.85}
                />
                <path
                  d={d}
                  fill="none"
                  stroke={isCompleted ? '#D6EFE5' : '#DCE9E4'}
                  strokeWidth={FLOW_SEGMENT_WIDTH}
                  strokeDasharray="10 26"
                  strokeLinecap="round"
                  className="level-path-flow"
                  style={{ animationDelay: `${i * 0.12}s` }}
                />
              </g>
            );
          })}

          {segmentPaths.map(({ i, a, b }) => {
            const status = getLevelStatus(filteredLevels[i], progress).status;
            const isCompleted = status === 'completed';
            const orbFill = isCompleted ? '#BFE4D4' : '#D7E6DF';
            const orbStroke = isCompleted ? '#0F7D63' : '#9DBDD0';
            return [1 / 3, 2 / 3].map((t, orbIndex) => {
              const p = cubicPoint(a, b, t);
              return (
                <circle
                  key={`orb-${i}-${orbIndex}`}
                  cx={p.x}
                  cy={p.y}
                  r={4.5}
                  fill={orbFill}
                  stroke={orbStroke}
                  strokeWidth={1.5}
                  className="level-path-pulse"
                  style={{ animationDelay: `${i * 0.18 + orbIndex * 0.25}s` }}
                />
              );
            });
          })}

          {nodePoints.map((point, i) => {
            const level = filteredLevels[i];
            const status = getLevelStatus(level, progress).status;
            const isLocked = status === 'locked';
            const nodeFill = isLocked ? '#FFFFFF' : '#0F7D63';
            const nodeStroke = isLocked ? '#9DBDD0' : '#B5DDCE';
            const nodeStrokeWidth = isLocked ? 5 : 12;
            return (
              <g key={`node-${i}`} filter={isLocked ? undefined : 'url(#level-node-shadow)'}>
                <circle
                  cx={point.x}
                  cy={point.y}
                  r={NODE_RADIUS}
                  fill={nodeFill}
                  stroke={nodeStroke}
                  strokeWidth={nodeStrokeWidth}
                >
                  <title>{`Level ${level.level}${status === 'completed' ? ' (completed)' : ''}`}</title>
                </circle>
                <text
                  x={point.x}
                  y={point.y}
                  textAnchor="middle"
                  dominantBaseline="central"
                  fill={isLocked ? '#9DBDD0' : '#FFFFFF'}
                  fontSize={24}
                  fontWeight={700}
                >
                  {level.level}
                </text>
              </g>
            );
          })}
        </svg>
      </div>

      {/* Level cards, each centred on its node */}
      {filteredLevels.map((level, index) => {
        const levelProgress = getLevelStatus(level, progress);
        const status = levelProgress.status;
        const isLocked = status === 'locked';
        const isCompleted = status === 'completed';
        const isCurrent = status === 'available';
        const top = nodePoints[index].y - CARD_HEIGHT / 2;

        return (
          <div
            key={level.id}
            className="absolute"
            style={{ left: pathWidth, top, width: `calc(100% - ${pathWidth}px)`, height: CARD_HEIGHT }}
          >
            <motion.button
              onClick={() => handleClick(level, status)}
              initial={{ opacity: 0, y: 16 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: index * 0.03, duration: 0.28 }}
              className={cn(
                'game-card group h-full w-full overflow-hidden text-left',
                'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2',
                isLocked && 'cursor-not-allowed border-[#D7E3DD] bg-[#FAFCFB] opacity-75 shadow-none hover:transform-none hover:shadow-none',
                isCompleted && 'border-[#BFD7CB] bg-white',
                isCurrent && 'border-[#7FB59D] bg-white ring-1 ring-[#BFE0D1]'
              )}
            >
              <div className="grid h-full grid-cols-[auto_1fr] items-center gap-x-3 gap-y-1.5 p-3 sm:grid-cols-[auto_1fr_auto] sm:gap-x-4 sm:p-4">
                <LevelThumbnail level={level} locked={isLocked} current={isCurrent} />

                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="inline-flex items-center rounded-full border border-[#D4E6DD] bg-[#F3F8F6] px-2 py-0.5 text-[10px] font-semibold uppercase tracking-[0.08em] text-[#356E5E]">
                      Level {level.level}
                    </span>
                    {isCurrent && (
                      <span className="inline-flex items-center rounded-full bg-[#0F7D63]/10 px-2 py-0.5 text-[10px] font-semibold text-[#0F7D63]">
                        Current
                      </span>
                    )}
                  </div>
                  <h3 className="mt-1.5 truncate text-sm font-semibold text-foreground sm:text-[15px]">{level.title}</h3>
                  <p className="mt-0.5 truncate text-xs text-muted-foreground">{level.tagline}</p>
                  <div className="mt-1.5 flex items-center gap-2 text-[11px] text-muted-foreground sm:hidden">
                    <span className="font-semibold text-foreground">+{level.xpReward} XP</span>
                    <span className="h-1 w-1 rounded-full bg-current opacity-60" />
                    <span>{formatTaskDuration(level.task.durationSec)}</span>
                  </div>
                </div>

                <div className="col-start-2 flex items-center justify-between gap-2 sm:col-start-3 sm:justify-end sm:gap-3">
                  <div className="hidden text-right sm:block">
                    <p className="text-xs font-semibold text-foreground">+{level.xpReward} XP</p>
                    <p className="mt-0.5 text-[11px] text-muted-foreground">{formatTaskDuration(level.task.durationSec)}</p>
                  </div>
                  <div
                    className={cn(
                      'inline-flex items-center gap-1.5 rounded-lg px-3 py-2 text-xs font-semibold transition-colors',
                      isLocked && 'bg-muted text-muted-foreground',
                      isCompleted && 'bg-[#EDF5F2] text-[#1F5C4C] group-hover:bg-[#E3F0EA]',
                      isCurrent && 'bg-primary text-primary-foreground shadow-sm'
                    )}
                  >
                    {isLocked ? (
                      <>
                        <Lock className="h-3.5 w-3.5" /> Locked
                      </>
                    ) : isCompleted ? (
                      <>
                        <Play className="h-3.5 w-3.5" /> Play again
                      </>
                    ) : (
                      <>
                        <Play className="h-3.5 w-3.5" /> Start level
                      </>
                    )}
                  </div>
                </div>
              </div>
            </motion.button>
          </div>
        );
      })}
        </div>
      )}
    </div>
  );
}
