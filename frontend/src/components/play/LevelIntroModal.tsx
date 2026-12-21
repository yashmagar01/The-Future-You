import { useEffect, useState } from 'react';
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogDescription } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Play, Volume2, VolumeX } from 'lucide-react';
import {
  getGameCameraLabel,
  getGameKindLabel,
  formatTaskDuration,
  type PlayLevel,
} from '@/data/playLevels';
import { AnamAvatar } from '@/components/companion/AnamAvatar';

interface LevelIntroModalProps {
  level: PlayLevel | null;
  open: boolean;
  onClose: () => void;
  onStart: (level: PlayLevel) => void;
}

export function LevelIntroModal({ level, open, onClose, onStart }: LevelIntroModalProps) {
  const [isBotSpeaking, setIsBotSpeaking] = useState(false);
  const [replayToken, setReplayToken] = useState(0);
  const [anamStatus, setAnamStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const anamReady = anamStatus === 'ready';
  const anamSpeech = level?.task
    ? `${level.game.label}. ${level.task.instruction} ${level.game.summary ?? ''}`.trim()
    : '';

  useEffect(() => {
    if (!open || !level?.task || typeof window === 'undefined' || !window.speechSynthesis) {
      if (typeof window !== 'undefined' && window.speechSynthesis) window.speechSynthesis.cancel();
      setIsBotSpeaking(false);
      return;
    }
    // Wait for the real Anam voice. Browser TTS is used only if Anam could not start.
    if (anamStatus !== 'error') {
      window.speechSynthesis.cancel();
      setIsBotSpeaking(false);
      return;
    }
    const speak = () => {
      window.speechSynthesis.cancel();
      const text = `${level.game.label}. ${level.task.instruction}`;
      const utterance = new SpeechSynthesisUtterance(text);
      utterance.rate = 0.96;
      utterance.pitch = 1.0;
      utterance.volume = 1;
      const voices = window.speechSynthesis.getVoices();
      const preferred =
        voices.find((v) => /google us english/i.test(v.name)) ||
        voices.find((v) => /samantha/i.test(v.name)) ||
        voices.find((v) => /microsoft zira|microsoft david/i.test(v.name)) ||
        voices.find((v) => v.lang === 'en-US') ||
        voices.find((v) => v.lang.startsWith('en'));
      if (preferred) utterance.voice = preferred;
      utterance.onstart = () => setIsBotSpeaking(true);
      utterance.onend = () => setIsBotSpeaking(false);
      utterance.onerror = () => setIsBotSpeaking(false);
      window.speechSynthesis.speak(utterance);
    };
    // Some browsers load voices async
    if (window.speechSynthesis.getVoices().length === 0) {
      const handler = () => { speak(); window.speechSynthesis.removeEventListener('voiceschanged', handler); };
      window.speechSynthesis.addEventListener('voiceschanged', handler);
      return () => window.speechSynthesis.removeEventListener('voiceschanged', handler);
    } else {
      speak();
    }
    return () => {
      window.speechSynthesis.cancel();
      setIsBotSpeaking(false);
    };
  }, [open, level?.id, replayToken, anamStatus]);

  return (
    <Dialog open={open && !!level} onOpenChange={(o) => { if (!o) { window.speechSynthesis?.cancel(); onClose(); } }}>
      <DialogContent className="sm:max-w-md max-h-[90vh] overflow-y-auto">
        {level && (
          <>
            <DialogHeader className="text-center sm:text-center">
              <DialogTitle className="text-2xl">
                Level {level.level}: {level.title}
              </DialogTitle>
              <DialogDescription className="text-center">{level.tagline}</DialogDescription>
            </DialogHeader>

            <div className="space-y-4">
              {/* Ananya introduces the level's mini-game (Duolingo-style popup) */}
              {level.task && (
                <div className="rounded-2xl bg-emerald-500/5 border border-emerald-500/30 p-4">
                  <div className="flex flex-col items-center gap-2">
                    <div className="flex items-end gap-2">
                      <AnamAvatar
                        isSpeaking={isBotSpeaking}
                        taskMode
                        live
                        size={72}
                        speakText={anamSpeech}
                        speakToken={replayToken}
                        onStatusChange={setAnamStatus}
                      />
                      <div className="mb-3 max-w-[190px] rounded-2xl rounded-bl-sm bg-white border border-emerald-500/30 px-3 py-2 text-left shadow-sm">
                        <p className="text-[11px] font-bold uppercase tracking-wide text-emerald-600">Ananya</p>
                        <p className="text-xs text-foreground/80 leading-snug">{level.game.summary}</p>
                      </div>
                    </div>
                    <p className="text-center font-bold text-lg mt-1">{level.game.label}</p>
                    <p className="text-center text-sm text-muted-foreground mt-1 leading-relaxed">"{level.task.instruction}"</p>
                  </div>
                  <div className="flex flex-wrap gap-2 justify-center mt-3">
                    <Badge variant="outline">{getGameKindLabel(level.game.kind)}</Badge>
                    <Badge variant="outline">{getGameCameraLabel(level.game)}</Badge>
                    {level.game.needsMic && (
                      <Badge variant="outline">~{formatTaskDuration(level.game.speakSeconds)} voice</Badge>
                    )}
                  </div>
                  <div className="flex items-center justify-center gap-2 mt-2">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      onClick={() => setReplayToken((n) => n + 1)}
                      className="text-xs"
                    >
                      {isBotSpeaking ? <Volume2 className="h-3.5 w-3.5 mr-1.5" /> : <VolumeX className="h-3.5 w-3.5 mr-1.5" />}
                      {anamReady ? 'Ananya is live' : isBotSpeaking ? 'Ananya is speaking...' : 'Hear Ananya again'}
                    </Button>
                  </div>
                  <p className="text-center text-[11px] text-muted-foreground mt-1">
                    {anamReady ? 'Ananya is ready. Tap Start to play the mini-game.' : isBotSpeaking ? 'Ananya is speaking...' : 'Tap Start to play the mini-game.'}
                  </p>
                </div>
              )}

              <div className="rounded-2xl bg-muted/50 border p-4">
                <p className="text-sm font-semibold text-foreground/90">Your mission:</p>
                <p className="text-sm text-muted-foreground mt-1 leading-relaxed">{level.prompt}</p>
              </div>

              {level.game.howToPlay && (
                <div className="rounded-2xl bg-violet-500/5 border border-violet-200/60 p-4">
                  <p className="text-sm font-semibold text-foreground/90">How to play:</p>
                  <p className="text-sm text-muted-foreground mt-1 leading-relaxed">{level.game.howToPlay}</p>
                  {level.game.challenges && level.game.challenges.length > 0 && (
                    <p className="mt-2 text-xs font-semibold text-violet-700">This level has {level.game.challenges.length} sub-missions — complete them to score higher.</p>
                  )}
                </div>
              )}

              <div className="flex flex-wrap gap-2 justify-center">
                <Badge variant="outline">{level.category}</Badge>
                <Badge variant="outline">Difficulty {level.difficulty}/10</Badge>
                <Badge variant="outline">~{Math.max(1, Math.round(level.durationTargetSec / 60))} min</Badge>
              </div>

              <div>
                <p className="text-xs font-semibold text-muted-foreground uppercase tracking-wide mb-2 text-center">
                  Focus areas
                </p>
                <div className="flex flex-wrap gap-2 justify-center">
                  {level.focusMetrics.map((m) => (
                    <span
                      key={m}
                      className="text-[11px] font-semibold px-2.5 py-1 rounded-full bg-accent/10 text-accent capitalize"
                    >
                      {m}
                    </span>
                  ))}
                </div>
              </div>
            </div>

            <div className="flex flex-col gap-2">
              <Button
                className="w-full bg-brand-green hover:bg-brand-green/90 text-white font-bold"
                onClick={() => onStart(level)}
              >
                <Play className="h-4 w-4 mr-2" /> Play Level {level.level}
              </Button>
              <Button variant="outline" className="w-full" onClick={onClose}>
                Back to Path
              </Button>
            </div>
          </>
        )}
      </DialogContent>
    </Dialog>
  );
}
