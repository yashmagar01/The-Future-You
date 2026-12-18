import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import html2canvas from 'html2canvas';
import { Award, Download, LoaderCircle, Share2, X } from 'lucide-react';
import type { LevelResult } from '@/contexts/PlayContext';
import { useAuth } from '@/contexts/AuthContext';

interface CertificateModalProps {
  open: boolean;
  result: LevelResult | null;
  rank?: number;
  totalMembers?: number;
  onClose: () => void;
}

const fmtDate = () =>
  new Date().toLocaleDateString('en-US', { year: 'numeric', month: 'long', day: 'numeric' });

const sanitize = (value: string) => value.replace(/[^a-z0-9]+/gi, '-').replace(/^-+|-+$/g, '');

export function CertificateModal({ open, result, rank = 0, totalMembers = 0, onClose }: CertificateModalProps) {
  const { user } = useAuth();
  const cardRef = useRef<HTMLDivElement>(null);
  const [busy, setBusy] = useState<'download' | 'share' | null>(null);
  const [note, setNote] = useState('');

  const memberName =
    (user?.user_metadata?.full_name as string | undefined)?.trim() ||
    (user?.user_metadata?.name as string | undefined)?.trim() ||
    user?.email?.split('@')[0] ||
    'Future You';

  useEffect(() => {
    if (!open) return;
    setNote('');
    setBusy(null);
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open || !result) return null;

  const fileName = `TheFutureYou_Certificate_Level${result.level.level}_${sanitize(memberName) || 'Member'}.png`;

  const capture = async () => {
    if (!cardRef.current) throw new Error('The certificate is still preparing. Please try again.');
    await document.fonts?.ready;
    await new Promise<void>((resolve) =>
      requestAnimationFrame(() => requestAnimationFrame(() => resolve()))
    );
    return html2canvas(cardRef.current, {
      scale: 3,
      backgroundColor: '#fdfbf5',
      useCORS: true,
      logging: false,
    });
  };

  const download = async () => {
    try {
      setNote('');
      setBusy('download');
      const canvas = await capture();
      const link = document.createElement('a');
      link.download = fileName;
      link.href = canvas.toDataURL('image/png');
      link.click();
      setNote('Saved to your downloads.');
    } catch (cause) {
      setNote(cause instanceof Error ? cause.message : 'Could not create the image. Please try again.');
    } finally {
      setBusy(null);
    }
  };

  const share = async () => {
    try {
      setNote('');
      setBusy('share');
      const canvas = await capture();
      const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/png'));
      if (blob) {
        const file = new File([blob], fileName, { type: 'image/png' });
        const nav = navigator as Navigator & { canShare?: (data: ShareData) => boolean };
        if (nav.canShare?.({ files: [file] })) {
          await navigator.share({
            files: [file],
            title: `Level ${result.level.level} cleared`,
            text: `I cleared Level ${result.level.level}: ${result.level.game?.label ?? result.level.title} on The Future You!`,
          });
          setNote('Shared!');
          return;
        }
      }
      // No native share sheet — fall back to a download.
      const link = document.createElement('a');
      link.download = fileName;
      link.href = canvas.toDataURL('image/png');
      link.click();
      setNote('Sharing is not available here, so we saved the image for you.');
    } catch (cause) {
      // AbortError = user closed the share sheet; not a real failure.
      if (cause instanceof DOMException && cause.name === 'AbortError') return;
      setNote(cause instanceof Error ? cause.message : 'Could not share the certificate.');
    } finally {
      setBusy(null);
    }
  };

  const stars = Math.max(0, Math.min(3, result.stars));

  return createPortal(
    <div
      className="fixed inset-0 z-[70] overflow-y-auto bg-slate-950/70 backdrop-blur-sm"
      onClick={() => busy === null && onClose()}
      role="presentation"
    >
      <div className="flex min-h-full items-center justify-center p-4">
        <section
          role="dialog"
          aria-modal="true"
          aria-label="Certificate of completion"
          className="w-full max-w-[780px]"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="mb-3 flex items-center justify-between px-1">
            <p className="flex items-center gap-2 text-sm font-semibold text-white/90">
              <Award className="h-4 w-4 text-amber-300" /> Your certificate
            </p>
            <button
              onClick={() => busy === null && onClose()}
              className="rounded-full bg-white/10 p-2 text-white/80 transition hover:bg-white/20"
              aria-label="Close certificate"
            >
              <X className="h-4 w-4" />
            </button>
          </div>

          {/* ── Captured certificate card ─────────────────────────────── */}
          <div
            ref={cardRef}
            className="relative mx-auto w-full overflow-hidden rounded-[28px] bg-[#fdfbf5] p-2.5 shadow-2xl"
          >
            <div className="relative rounded-[22px] border border-[#c9a24b]/80 p-1.5">
              <div
                className="relative overflow-hidden rounded-[17px] px-7 py-9 sm:px-12 sm:py-11"
                style={{
                  background:
                    'radial-gradient(120% 120% at 50% 0%, #fffdf7 0%, #fbf4e2 55%, #f1e3c0 100%)',
                }}
              >
                {/* corner flourishes */}
                <span className="pointer-events-none absolute left-4 top-4 h-7 w-7 rounded-tl-md border-l-2 border-t-2 border-[#c9a24b]/70" />
                <span className="pointer-events-none absolute right-4 top-4 h-7 w-7 rounded-tr-md border-r-2 border-t-2 border-[#c9a24b]/70" />
                <span className="pointer-events-none absolute bottom-4 left-4 h-7 w-7 rounded-bl-md border-b-2 border-l-2 border-[#c9a24b]/70" />
                <span className="pointer-events-none absolute bottom-4 right-4 h-7 w-7 rounded-br-md border-b-2 border-r-2 border-[#c9a24b]/70" />

                {/* faint watermark */}
                <span className="pointer-events-none absolute inset-0 flex items-center justify-center text-[220px] font-serif leading-none text-[#c9a24b]/[0.05] select-none">
                  TFY
                </span>

                <div className="relative text-center">
                  <div className="flex items-center justify-center gap-2 text-[10px] font-bold uppercase tracking-[0.5em] text-[#a67c2e]">
                    The Future You
                  </div>
                  <div className="mx-auto mt-4 h-px w-24 bg-gradient-to-r from-transparent via-[#c9a24b] to-transparent" />

                  <h2 className="mt-4 font-serif text-4xl font-bold tracking-wide text-[#123c2f] sm:text-5xl">
                    Certificate
                  </h2>
                  <p className="mt-1 text-[10px] font-semibold uppercase tracking-[0.45em] text-[#a67c2e] sm:text-[11px]">
                    of Completion
                  </p>

                  <p className="mt-6 text-[11px] uppercase tracking-[0.3em] text-slate-500">
                    This certifies that
                  </p>
                  <p className="mt-2 font-serif text-3xl italic leading-tight text-[#0f2f24] sm:text-4xl">
                    {memberName}
                  </p>
                  <p className="mt-3 text-sm text-slate-600">has successfully completed</p>
                  <p className="mt-1 text-lg font-bold text-[#123c2f] sm:text-xl">
                    Level {result.level.level} · {result.level.game?.label ?? result.level.title}
                  </p>

                  {/* seal */}
                  <div className="relative my-6 flex items-center justify-center">
                    <span
                      className="absolute top-[70%] left-1/2 h-7 w-5 -translate-x-[130%] rotate-[18deg] rounded-b-sm"
                      style={{ background: 'linear-gradient(180deg,#0f7a5a,#0b5c44)' }}
                    />
                    <span
                      className="absolute top-[70%] left-1/2 h-7 w-5 translate-x-[30%] -rotate-[18deg] rounded-b-sm"
                      style={{ background: 'linear-gradient(180deg,#0f7a5a,#0b5c44)' }}
                    />
                    <div className="relative flex h-24 w-24 items-center justify-center rounded-full shadow-lg"
                      style={{
                        background:
                          'radial-gradient(circle at 32% 26%, #f9ecb8 0%, #e4c25c 42%, #c9a24b 72%, #a67c2e 100%)',
                      }}
                    >
                      <span className="absolute inset-1.5 rounded-full border border-[#fff7db]/80" />
                      <span className="absolute inset-3 rounded-full border border-[#8a651f]/30" />
                      <div className="relative text-center leading-none">
                        <div className="text-[8px] font-bold uppercase tracking-[0.2em] text-[#5c430f]">Level</div>
                        <div className="font-serif text-2xl font-bold text-[#5c430f]">{result.level.level}</div>
                        <div className="text-[7px] font-bold uppercase tracking-[0.2em] text-[#5c430f]">Cleared</div>
                      </div>
                    </div>
                  </div>

                  {/* stats */}
                  <div className="grid grid-cols-3 divide-x divide-[#c9a24b]/30 border-y border-[#c9a24b]/30 py-3">
                    <div>
                      <p className="text-[9px] font-bold uppercase tracking-[0.18em] text-[#a67c2e]">Score</p>
                      <p className="mt-0.5 font-serif text-2xl font-bold text-[#123c2f]">
                        {Math.round(result.score)}
                      </p>
                    </div>
                    <div>
                      <p className="text-[9px] font-bold uppercase tracking-[0.18em] text-[#a67c2e]">Rating</p>
                      <p className="mt-0.5 text-lg font-semibold tracking-[0.1em] text-[#c9a24b]">{stars} / 3</p>
                    </div>
                    <div>
                      <p className="text-[9px] font-bold uppercase tracking-[0.18em] text-[#a67c2e]">Standing</p>
                      <p className="mt-0.5 font-serif text-2xl font-bold text-[#123c2f]">
                        {rank > 0 ? `#${rank}` : '—'}
                        {rank > 0 && totalMembers > 1 && (
                          <span className="ml-0.5 text-xs font-normal text-slate-500">/{totalMembers}</span>
                        )}
                      </p>
                    </div>
                  </div>

                  {/* footer */}
                  <div className="mt-6 flex items-end justify-between gap-4 text-left">
                    <div>
                      <p className="text-[9px] font-bold uppercase tracking-[0.18em] text-[#a67c2e]">Awarded</p>
                      <p className="mt-1 text-sm font-semibold text-[#123c2f]">{fmtDate()}</p>
                    </div>
                    <div className="text-right">
                      <p className="font-serif text-lg italic text-[#0f2f24]">The Future You</p>
                      <div className="ml-auto mt-1 h-px w-32 bg-[#c9a24b]/60" />
                      <p className="mt-1 text-[9px] uppercase tracking-[0.18em] text-slate-500">
                        Keep speaking up
                      </p>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* ── Actions (not part of the captured image) ──────────────── */}
          <div className="mt-4 flex flex-col gap-2 sm:flex-row">
            <button
              onClick={download}
              disabled={busy !== null}
              className="inline-flex flex-1 items-center justify-center gap-2 rounded-2xl bg-amber-400 px-5 py-3 font-bold text-[#3a2a05] shadow-lg transition hover:bg-amber-300 disabled:opacity-60"
            >
              {busy === 'download' ? (
                <LoaderCircle className="h-4 w-4 animate-spin" />
              ) : (
                <Download className="h-4 w-4" />
              )}
              Download PNG
            </button>
            <button
              onClick={share}
              disabled={busy !== null}
              className="inline-flex flex-1 items-center justify-center gap-2 rounded-2xl border border-white/25 bg-white/10 px-5 py-3 font-semibold text-white transition hover:bg-white/20 disabled:opacity-60"
            >
              {busy === 'share' ? (
                <LoaderCircle className="h-4 w-4 animate-spin" />
              ) : (
                <Share2 className="h-4 w-4" />
              )}
              Share
            </button>
          </div>
          {note && <p className="mt-2 text-center text-sm text-white/70">{note}</p>}
        </section>
      </div>
    </div>,
    document.body
  );
}
