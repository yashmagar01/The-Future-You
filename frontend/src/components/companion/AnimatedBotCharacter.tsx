import { motion } from 'framer-motion';
import { cn } from '@/lib/utils';

interface AnimatedBotCharacterProps {
  /** True while the mascot is speaking (streaming a response or TTS). */
  isSpeaking?: boolean;
  /** True when the mascot is delivering the current play task. */
  taskMode?: boolean;
  /** Pixel size of the mascot. Defaults to 64. */
  size?: number;
  className?: string;
}

/**
 * Fallback speaking coach shown only when the local Future-You avatar cannot start.
 *
 * A soft, familiar mascot (big sparkly eyes, blush, little headset) instead of
 * a cold robot. She floats, blinks and lip-syncs while she talks.
 */
export function AnimatedBotCharacter({
  isSpeaking = false,
  taskMode = false,
  size = 64,
  className,
}: AnimatedBotCharacterProps) {
  const blink = {
    scaleY: [1, 0.08, 1],
    transition: { duration: 0.16, repeat: Infinity, repeatDelay: 3.6, ease: 'easeInOut' },
  } as const;

  return (
    <div
      className={cn('relative flex items-center justify-center shrink-0', className)}
      style={{ width: size, height: size }}
      aria-hidden="true"
    >
      {/* Soft aura */}
      <div
        className="absolute inset-0 rounded-full blur-xl"
        style={{ background: 'radial-gradient(circle, rgba(45,212,191,0.55) 0%, rgba(45,212,191,0) 70%)' }}
      />

      {/* Task-mode energy rings */}
      {taskMode && (
        <>
          <motion.div
            className="absolute inset-[-8%] rounded-full border-2 border-teal-400/60"
            animate={{ scale: [0.9, 1.12, 0.9], opacity: [0.35, 0.9, 0.35] }}
            transition={{ duration: 2.2, repeat: Infinity, ease: 'easeInOut' }}
          />
          <motion.span
            className="absolute -top-1 -right-1 text-[10px]"
            animate={{ y: [0, -3, 0], opacity: [0.5, 1, 0.5], rotate: [0, 12, 0] }}
            transition={{ duration: 1.8, repeat: Infinity }}
          >
            ✨
          </motion.span>
        </>
      )}

      <motion.svg
        viewBox="0 0 120 120"
        width={size}
        height={size}
        className="relative drop-shadow-[0_6px_10px_rgba(13,148,136,0.35)]"
        animate={
          isSpeaking
            ? { y: [0, -2.5, 0], rotate: [-1, 1, -1] }
            : { y: [0, -1.8, 0], rotate: [0, 0.8, 0] }
        }
        transition={{ duration: isSpeaking ? 0.9 : 3.2, repeat: Infinity, ease: 'easeInOut' }}
      >
        <defs>
          <linearGradient id="coach-hair" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#5eead4" />
            <stop offset="55%" stopColor="#2dd4bf" />
            <stop offset="100%" stopColor="#0d9488" />
          </linearGradient>
          <linearGradient id="coach-skin" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#ffe9dc" />
            <stop offset="100%" stopColor="#ffd3be" />
          </linearGradient>
          <linearGradient id="coach-hoodie" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#34d399" />
            <stop offset="100%" stopColor="#059669" />
          </linearGradient>
          <radialGradient id="coach-eye" cx="50%" cy="35%" r="70%">
            <stop offset="0%" stopColor="#0f766e" />
            <stop offset="100%" stopColor="#042f2e" />
          </radialGradient>
        </defs>

        {/* Body / hoodie */}
        <path d="M32 118c0-16 12-25 28-25s28 9 28 25Z" fill="url(#coach-hoodie)" />
        <path d="M50 96c3 4 17 4 20 0" stroke="#ecfdf5" strokeWidth="2" fill="none" strokeLinecap="round" opacity="0.8" />

        {/* Back hair */}
        <ellipse cx="60" cy="56" rx="39" ry="41" fill="url(#coach-hair)" />
        <path d="M24 58c-4 20 2 34 10 40 2-14 1-27-1-36Z" fill="#0f766e" opacity="0.55" />
        <path d="M96 58c4 20-2 34-10 40-2-14-1-27 1-36Z" fill="#0f766e" opacity="0.55" />

        {/* Ears */}
        <circle cx="33" cy="63" r="6" fill="url(#coach-skin)" />
        <circle cx="87" cy="63" r="6" fill="url(#coach-skin)" />

        {/* Face */}
        <ellipse cx="60" cy="61" rx="29" ry="30" fill="url(#coach-skin)" />

        {/* Front hair / bangs */}
        <path
          d="M31 57c1-20 13-31 29-31s28 11 29 31c-5-8-10-12-15-13-3 6-7 8-12 8-3-5-5-8-7-8-3 4-5 9-6 15-4-4-7-6-9-6-4 2-7 6-9 4Z"
          fill="url(#coach-hair)"
        />
        <path d="M31 57c2 8 5 12 8 14" stroke="#0f766e" strokeWidth="2.5" fill="none" strokeLinecap="round" opacity="0.5" />
        <path d="M89 57c-2 8-5 12-8 14" stroke="#0f766e" strokeWidth="2.5" fill="none" strokeLinecap="round" opacity="0.5" />

        {/* Ahoge (cowlick) */}
        <motion.path
          d="M61 26c1-9 9-13 15-10 4 2 4 8 0 9-3 1-5-2-3-4"
          stroke="#2dd4bf"
          strokeWidth="3"
          fill="none"
          strokeLinecap="round"
          animate={{ rotate: [-4, 5, -4] }}
          transition={{ duration: 2.6, repeat: Infinity, ease: 'easeInOut' }}
          style={{ transformOrigin: '61px 26px' }}
        />

        {/* Eyes */}
        <g>
          {[49, 71].map((cx, i) => (
            <motion.g
              key={cx}
              animate={blink}
              transition={{ ...blink.transition, delay: i * 0.06 }}
              style={{ transformOrigin: `${cx}px 63px` }}
            >
              <ellipse cx={cx} cy="63" rx="7" ry="8.6" fill="url(#coach-eye)" />
              <circle cx={cx - 2.2} cy="60" r="2.6" fill="#ffffff" />
              <circle cx={cx + 2.4} cy="65" r="1.3" fill="#99f6e4" opacity="0.9" />
            </motion.g>
          ))}
          {/* Brows */}
          <path d="M44 51c2-2 6-2 9-1" stroke="#0f766e" strokeWidth="1.8" fill="none" strokeLinecap="round" opacity="0.65" />
          <path d="M67 50c3-1 7-1 9 1" stroke="#0f766e" strokeWidth="1.8" fill="none" strokeLinecap="round" opacity="0.65" />
        </g>

        {/* Blush */}
        <ellipse cx="41" cy="73" rx="5.5" ry="3.2" fill="#fb7185" opacity="0.4" />
        <ellipse cx="79" cy="73" rx="5.5" ry="3.2" fill="#fb7185" opacity="0.4" />

        {/* Nose */}
        <circle cx="60" cy="70" r="1.2" fill="#f0a58f" opacity="0.8" />

        {/* Mouth */}
        <motion.ellipse
          cx="60"
          cy="78"
          rx="3.6"
          ry="1.6"
          fill="#b45353"
          style={{ transformBox: 'fill-box', transformOrigin: 'center' }}
          animate={isSpeaking ? { scaleY: [0.75, 2, 0.75], scaleX: [1, 0.85, 1] } : { scaleY: 1, scaleX: 1 }}
          transition={{ duration: 0.25, repeat: isSpeaking ? Infinity : 0, ease: 'easeInOut' }}
        />
        <path d="M57 77.5c1.4 1.6 4.6 1.6 6 0" stroke="#7f1d1d" strokeWidth="0.8" fill="none" strokeLinecap="round" opacity="0.5" />

        {/* Headset band */}
        <path d="M28 54c2-18 15-28 32-28s30 10 32 28" stroke="#f8fafc" strokeWidth="4.5" fill="none" strokeLinecap="round" />
        <path d="M28 54c2-18 15-28 32-28s30 10 32 28" stroke="#14b8a6" strokeWidth="1.6" fill="none" strokeLinecap="round" />
        {/* Ear cups */}
        <rect x="21" y="54" width="11" height="16" rx="5.5" fill="#f8fafc" stroke="#14b8a6" strokeWidth="1.5" />
        <rect x="88" y="54" width="11" height="16" rx="5.5" fill="#f8fafc" stroke="#14b8a6" strokeWidth="1.5" />
        {/* Mic boom */}
        <path d="M27 68c0 8 6 13 12 13" stroke="#14b8a6" strokeWidth="2" fill="none" strokeLinecap="round" />
        <circle cx="40" cy="81" r="2.6" fill="#14b8a6" />
        <motion.circle
          cx="40"
          cy="81"
          r="2.6"
          fill="none"
          stroke="#5eead4"
          style={{ transformBox: 'fill-box', transformOrigin: 'center' }}
          animate={isSpeaking ? { scale: [1, 2.1], opacity: [0.8, 0] } : { scale: 1, opacity: 0 }}
          transition={{ duration: 0.8, repeat: isSpeaking ? Infinity : 0 }}
        />

        {/* Hair clip accent */}
        <path d="M78 39l4-3 4 3-4 3Z" fill="#fbbf24" opacity="0.95" />
      </motion.svg>
    </div>
  );
}
