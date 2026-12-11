import { motion } from 'framer-motion';

import { Lock, Play, Star, Zap, Bot, Check } from 'lucide-react';

import {

  PLAY_LEVELS,

  getLevelStatus,

  getGameCameraLabel,

  getGameKindLabel,

  getLevelGuide,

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



/** Use the level's own category so the badge never contradicts the content. */

const difficultyLabel = (level: PlayLevel) => level.category.split('·')[0].trim();



export function LevelPath({ onSelectLevel }: LevelPathProps) {

  const { progress } = usePlay();

  const { toast } = useToast();



  const handleSelect = (level: PlayLevel) => {

    const status = getLevelStatus(level, progress);

    if (status.status === 'locked') {

      toast({

        title: 'Level Locked 🔒',

        description: `Clear Level ${level.level - 1} to unlock "${level.title}".`,

        variant: 'destructive',

      });

      return;

    }

    onSelectLevel(level);

    analytics.trackPlayStarted(level.id, level.level).catch(() => {});

  };



  return (

    <div className="relative max-w-xl mx-auto">

      {/* Vertical connector line behind the path */}

      <div

        className="absolute left-[23px] top-6 bottom-6 w-px bg-gradient-to-b from-emerald-300 via-emerald-400 to-emerald-600/30"

        aria-hidden="true"

      />



      <div>

        {PLAY_LEVELS.map((level, index) => {

          const status = getLevelStatus(level, progress);

          const isDone = status.status === 'completed';

          const isCurrent = status.status === 'available';

          const isLocked = status.status === 'locked';



          return (

            <div key={level.id} className="relative pb-8 last:pb-0">

              {/* Level node on the path */}

              <div className="absolute left-0 top-1/2 -translate-y-1/2 z-10">

                <motion.div

                  initial={{ scale: 0.4, opacity: 0 }}

                  animate={{ scale: 1, opacity: 1 }}

                  transition={{ delay: 0.06 * index, type: 'spring', stiffness: 260, damping: 16 }}

                >

                  {(() => {
                    const palettes = [
                      { ring: 'from-emerald-400 to-teal-500', glow: 'shadow-emerald-200/70', soft: 'from-emerald-50 to-teal-50' },
                      { ring: 'from-sky-400 to-cyan-500', glow: 'shadow-sky-200/70', soft: 'from-sky-50 to-cyan-50' },
                      { ring: 'from-amber-400 to-orange-500', glow: 'shadow-amber-200/70', soft: 'from-amber-50 to-orange-50' },
                      { ring: 'from-violet-400 to-fuchsia-500', glow: 'shadow-violet-200/70', soft: 'from-violet-50 to-fuchsia-50' },
                      { ring: 'from-rose-400 to-pink-500', glow: 'shadow-rose-200/70', soft: 'from-rose-50 to-pink-50' },
                      { ring: 'from-lime-400 to-green-500', glow: 'shadow-lime-200/70', soft: 'from-lime-50 to-green-50' },
                    ];
                    const p = palettes[index % palettes.length];
                    return isLocked ? (
                    <div className={cn('w-14 h-14 rounded-2xl bg-gradient-to-br border border-slate-200 flex items-center justify-center text-2xl opacity-60 grayscale dark:border-border shadow-sm', p.soft)}>
                      <span className="leading-none">{level.emoji}</span>
                    </div>
                  ) : (
                    <div className="relative">
                      {isCurrent && <div className={cn('absolute -inset-1.5 rounded-[1.1rem] bg-gradient-to-br opacity-35 animate-pulse', p.ring)} />}
                      <div className={cn('relative w-14 h-14 rounded-2xl p-[2px] shadow-lg transition-all duration-300 bg-gradient-to-br', p.ring, p.glow)}>
                        <div className={cn('w-full h-full rounded-[0.9rem] flex items-center justify-center text-2xl', isDone ? 'bg-white/20' : 'bg-white/95 dark:bg-slate-900/80')}>
                          <span className="leading-none drop-shadow-sm">{level.emoji}</span>
                        </div>
                        {isDone && (
                          <span className="absolute -bottom-1.5 -right-1.5 flex h-5 w-5 items-center justify-center rounded-full bg-emerald-500 text-white border-2 border-white shadow-sm">
                            <Check className="h-3 w-3" />
                          </span>
                        )}
                        {isCurrent && !isDone && (
                          <span className="absolute -bottom-1.5 -right-1.5 flex h-5 w-5 items-center justify-center rounded-full bg-white text-emerald-600 border border-emerald-200 shadow-sm">
                            <Play className="h-2.5 w-2.5 fill-current ml-0.5" />
                          </span>
                        )}
                      </div>
                    </div>
                  );
                  })()}

                </motion.div>

              </div>



              {/* Level card */}

              <div className="pl-14">

                <motion.div

                  initial={{ opacity: 0, y: 12 }}

                  animate={{ opacity: 1, y: 0 }}

                  transition={{ delay: 0.06 * index, duration: 0.35 }}

                  className={cn(

                    'relative overflow-hidden rounded-3xl border p-5 transition-all duration-300',

                    isLocked

                      ? 'bg-slate-50/80 border-slate-200/80 opacity-75 dark:bg-muted/30 dark:border-border/60'

                      : isDone

                        ? 'bg-gradient-to-br from-emerald-50 to-white border-emerald-200/80 shadow-sm dark:from-emerald-950/20 dark:to-card'

                        : 'bg-gradient-to-br from-white via-emerald-50/40 to-teal-50/50 border-emerald-200/70 shadow-md shadow-emerald-100/50 hover:shadow-lg hover:-translate-y-0.5 hover:border-emerald-300 dark:from-card dark:via-emerald-950/10 dark:to-card dark:border-emerald-800/40'

                  )}

                >

                  {!isLocked && !isDone && (
                    <div className="absolute inset-x-0 top-0 h-1 bg-gradient-to-r from-emerald-400 via-teal-400 to-green-300" />
                  )}
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <div className="flex items-start gap-3">
                        <span className="flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-emerald-50 to-amber-50 shadow-sm border border-emerald-100 text-2xl shrink-0 dark:from-emerald-950/40 dark:to-amber-950/20 dark:border-emerald-800/40">{level.emoji}</span>
                        <div className="min-w-0">
                          <div className="flex items-center gap-2 flex-wrap">
                            <h3 className="font-bold text-lg leading-tight">Level {level.level}</h3>
                            {isCurrent && <span className="text-[10px] font-bold uppercase tracking-wide px-2 py-0.5 rounded-full bg-emerald-500 text-white">Next mission</span>}
                            <span className="text-[11px] font-bold uppercase tracking-wide px-2 py-0.5 rounded-full bg-primary/10 text-primary">{difficultyLabel(level)}</span>
                            <span className="flex items-center gap-1 text-[11px] font-bold text-amber-500 bg-amber-500/10 px-2 py-0.5 rounded-full"><Zap className="h-3 w-3" /> +{level.xpReward} XP</span>
                          </div>
                          <p className="text-sm font-semibold text-foreground/85 mt-1.5">
                            {level.title} <span className="text-muted-foreground font-medium">· {level.tagline}</span>
                          </p>
                        </div>
                      </div>
                    </div>



                    {isLocked ? (

                      <div className="flex items-center gap-1.5 text-xs font-bold text-muted-foreground px-3 py-1.5">

                        <Lock className="h-3.5 w-3.5" /> LOCKED

                      </div>

                    ) : (

                      <button

                        type="button"

                        onClick={() => handleSelect(level)}

                        className={cn(

                          'inline-flex items-center gap-1.5 rounded-full px-4 py-2.5 text-xs font-bold transition-all shrink-0',

                          isDone

                            ? 'bg-emerald-100 text-emerald-700 hover:bg-emerald-200 dark:bg-emerald-500/15 dark:text-emerald-300'

                            : 'bg-emerald-600 text-white hover:bg-emerald-500 shadow-md shadow-emerald-600/20'

                        )}

                      >

                        <Play className="h-3.5 w-3.5" />

                        {isDone ? 'Play again' : 'Start level'}

                      </button>

                    )}

                  </div>



                  <p className="mt-3 text-sm text-muted-foreground leading-relaxed">{level.prompt}</p>



                  <div className="mt-3 rounded-2xl border border-amber-200/70 bg-amber-50/60 p-3 dark:border-amber-800/30 dark:bg-amber-950/10">

                    <p className="text-[10px] font-bold uppercase tracking-wide text-amber-700 dark:text-amber-400">

                      🎯 Confidence goal

                    </p>

                    <p className="mt-1 text-xs font-semibold text-foreground/85">{getLevelGuide(level).confidence}</p>

                    <p className="mt-1 text-[11px] text-muted-foreground">

                      <span className="font-bold text-emerald-700">Step 1:</span> {getLevelGuide(level).steps[0]}

                    </p>

                    <p className="mt-0.5 text-[10px] text-muted-foreground">

                      Open the level and Mochi walks you through every step.

                    </p>

                  </div>



                  {level.game && (

                    <div className="mt-3 flex items-start gap-3 rounded-2xl bg-white/80 border border-emerald-100 p-3.5 dark:bg-emerald-950/20 dark:border-emerald-800/30">

                      <div className="flex h-8 w-8 items-center justify-center rounded-xl bg-emerald-100 text-emerald-700 shrink-0 dark:bg-emerald-900/50 dark:text-emerald-300">
                        <Bot className="h-4 w-4" />
                      </div>

                      <div className="min-w-0">

                        <p className="text-xs font-bold text-emerald-800 dark:text-emerald-300">

                          {getGameKindLabel(level.game.kind)}: {level.game.label}

                        </p>

                        <p className="text-xs text-muted-foreground mt-0.5 leading-relaxed">{level.game.summary}</p>

                        <p className="text-[11px] font-semibold text-emerald-700/80 mt-1.5 dark:text-emerald-400/90">

                          {getGameCameraLabel(level.game)}

                          {level.game.needsMic && ` · ~${formatTaskDuration(level.game.speakSeconds)} voice`}

                        </p>

                      </div>

                    </div>

                  )}



                  <div className="mt-3 flex flex-wrap items-center gap-2">

                    <span className="text-xs font-semibold text-muted-foreground">Focus:</span>

                    {level.focusMetrics.map((m) => (

                      <span

                        key={m}

                        className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-accent/10 text-accent capitalize"

                      >

                        {m}

                      </span>

                    ))}

                  </div>



                  <div className="mt-3 flex items-center justify-between text-xs text-muted-foreground">

                    <span>

                      Best score:{' '}

                      <strong className="text-foreground">{status.bestScore > 0 ? status.bestScore : level.unlockAfterScore}+</strong>

                    </span>

                    <div className="flex items-center gap-1.5">

                      {isDone ? (

                        <div className="flex items-center gap-1">

                          {[1, 2, 3].map((starNum) => (

                            <Star

                              key={starNum}

                              className={cn(

                                'h-3.5 w-3.5',

                                starNum <= status.stars ? 'text-amber-400 fill-amber-400' : 'text-muted-foreground/30 fill-none'

                              )}

                            />

                          ))}

                          <span className="text-xs font-semibold text-emerald-600 ml-1">Cleared</span>

                        </div>

                      ) : (

                        <span>Clear at {level.unlockAfterScore}+</span>

                      )}

                    </div>

                  </div>

                </motion.div>

              </div>

            </div>

          );

        })}

      </div>

    </div>

  );

}



