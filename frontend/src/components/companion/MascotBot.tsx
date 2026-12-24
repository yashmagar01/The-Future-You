import { cn } from '@/lib/utils';

export type MascotState = 'idle' | 'hello' | 'listening' | 'thinking' | 'calm' | 'happy' | 'celebrate';

interface MascotBotProps {
  state?: MascotState;
  size?: number;
  className?: string;
}

const COMMON_SHADOW = <ellipse cx="200" cy="364" rx="72" ry="9" fill="#17262A" opacity=".12" />;

const BOT_ARMS = {
  hello: (
    <>
      <g id="arm-l" transform="rotate(8 140 262)"><ellipse cx="128" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="128" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
      <g id="arm-r" transform="rotate(-140 260 262)"><ellipse cx="272" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="272" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
    </>
  ),
  listening: (
    <>
      <g id="arm-l" transform="rotate(6 140 262)"><ellipse cx="128" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="128" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
      <g id="arm-r" transform="rotate(-6 260 262)"><ellipse cx="272" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="272" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
    </>
  ),
  thinking: (
    <>
      <g id="arm-l" transform="rotate(20 140 262)"><ellipse cx="128" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="128" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
      <g id="arm-r" transform="rotate(-20 260 262)"><ellipse cx="272" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="272" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
    </>
  ),
  calm: (
    <>
      <g id="arm-l" transform="rotate(8 140 262)"><ellipse cx="128" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="128" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
      <g id="arm-r" transform="rotate(-8 260 262)"><ellipse cx="272" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="272" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
    </>
  ),
  happy: (
    <>
      <g id="arm-l" transform="rotate(26 140 262)"><ellipse cx="128" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="128" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
      <g id="arm-r" transform="rotate(-26 260 262)"><ellipse cx="272" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="272" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
    </>
  ),
  celebrate: (
    <>
      <g id="arm-l" transform="rotate(140 140 262)"><ellipse cx="128" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="128" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
      <g id="arm-r" transform="rotate(-140 260 262)"><ellipse cx="272" cy="300" rx="16" ry="42" fill="#E8F4EF" stroke="#B4C9C0" strokeWidth="2"/><ellipse cx="272" cy="330" rx="16" ry="14" fill="#D6E2DD" opacity=".7"/></g>
    </>
  ),
};

const BODY = (
  <>
    <ellipse cx="200" cy="288" rx="64" ry="72" fill="#F4F6F4" stroke="#B4C9C0" strokeWidth="2"/>
    <path d="M140,300 A64,72 0 0 0 260,300 Q200,330 140,300Z" fill="#D6E2DD" opacity=".8"/>
    <path d="M146,262 Q200,282 254,262" fill="none" stroke="#B4C9C0" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"/>
    <circle cx="200" cy="304" r="7" fill="#A9D4C2" stroke="#B4C9C0" strokeWidth="1.5"/>
    <rect x="187" y="224" width="26" height="16" rx="8" fill="#D6E2DD"/>
  </>
);

const HEAD_BASE = (
  <>
    <rect x="102" y="146" width="24" height="52" rx="12" fill="#A9D4C2" stroke="#B4C9C0" strokeWidth="2"/>
    <rect x="274" y="146" width="24" height="52" rx="12" fill="#A9D4C2" stroke="#B4C9C0" strokeWidth="2"/>
    <rect x="118" y="106" width="164" height="124" rx="56" fill="#F4F6F4" stroke="#B4C9C0" strokeWidth="2"/>
    <path d="M126,200 Q200,246 274,200 Q268,230 200,230 Q132,230 126,200Z" fill="#D6E2DD" opacity=".7"/>
    <rect x="136" y="124" width="128" height="86" rx="40" fill="#1E3138"/>
    <path d="M150,140 Q170,128 196,128" fill="none" stroke="#fff" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round" opacity=".14"/>
  </>
);

const EYES_HELLO = (
  <g id="eyes">
    <path d="M157,176 A13,15 0 0 1 183,176 Z" fill="#8EF0CE"/>
    <path d="M161,172 a9,9 0 0 1 8,-6" fill="none" stroke="#fff" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" opacity=".6"/>
    <path d="M217,176 A13,15 0 0 1 243,176 Z" fill="#8EF0CE"/>
    <path d="M221,172 a9,9 0 0 1 8,-6" fill="none" stroke="#fff" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" opacity=".6"/>
  </g>
);
const EYES_LISTENING = (
  <g id="eyes">
    <ellipse cx="170" cy="172" rx="13" ry="17" fill="#8EF0CE"/>
    <ellipse cx="173" cy="166" rx="4" ry="5" fill="#fff" opacity=".7"/>
    <ellipse cx="230" cy="172" rx="13" ry="17" fill="#8EF0CE"/>
    <ellipse cx="233" cy="166" rx="4" ry="5" fill="#fff" opacity=".7"/>
  </g>
);
const EYES_THINKING = (
  <g id="eyes">
    <path d="M157,176 A11,13 0 0 1 179,176 Z" fill="#8EF0CE"/>
    <ellipse cx="230" cy="172" rx="14" ry="18" fill="#8EF0CE"/>
    <ellipse cx="233" cy="166" rx="4" ry="5" fill="#fff" opacity=".7"/>
  </g>
);
const EYES_CALM_HAPPY = (
  <g id="eyes">
    <path d="M156,182 Q170,162 184,182" fill="none" stroke="#8EF0CE" strokeWidth="6" strokeLinecap="round" strokeLinejoin="round"/>
    <path d="M216,182 Q230,162 244,182" fill="none" stroke="#8EF0CE" strokeWidth="6" strokeLinecap="round" strokeLinejoin="round"/>
  </g>
);
const EYES_HAPPY = (
  <g id="eyes">
    <path d="M156,182 Q170,162 184,182" fill="none" stroke="#8EF0CE" strokeWidth="6" strokeLinecap="round" strokeLinejoin="round"/>
    <path d="M216,182 Q230,162 244,182" fill="none" stroke="#8EF0CE" strokeWidth="6" strokeLinecap="round" strokeLinejoin="round"/>
  </g>
);

const MOUTH_HELLO = <g id="mouth"><path d="M190,198 Q200,207 210,198" fill="none" stroke="#8EF0CE" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round"/></g>;
const MOUTH_LISTENING = <g id="mouth"><path d="M192,199 Q200,203 208,199" fill="none" stroke="#8EF0CE" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"/></g>;
const MOUTH_THINKING = <g id="mouth"><path d="M193,201 H207" fill="none" stroke="#8EF0CE" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round"/></g>;
const MOUTH_CALM = <g id="mouth"><path d="M192,199 Q200,203 208,199" fill="none" stroke="#8EF0CE" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"/></g>;
const MOUTH_HAPPY = <g id="mouth"><path d="M184,194 Q200,214 216,194 Z" fill="#8EF0CE"/></g>;

const EXTRA = {
  listening: (
    <>
      <path d="M300,150 q10,22 0,44" fill="none" stroke="#0F7D63" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round" opacity="0.8"/>
      <path d="M316,150 q13,22 0,44" fill="none" stroke="#0F7D63" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round" opacity="0.55"/>
      <path d="M332,150 q16,22 0,44" fill="none" stroke="#0F7D63" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round" opacity="0.3"/>
    </>
  ),
  thinking: (
    <>
      <circle cx="290" cy="92" r="5" fill="#0F7D63" opacity=".7"/>
      <circle cx="312" cy="72" r="7" fill="#0F7D63" opacity=".7"/>
      <circle cx="340" cy="48" r="9" fill="#0F7D63" opacity=".7"/>
    </>
  ),
  celebrate: (
    <>
      <path d="M70,95 l-14,-12" fill="none" stroke="#8A5A14" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"/>
      <path d="M330,95 l14,-12" fill="none" stroke="#8A5A14" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"/>
      <path d="M200,22 l0,-14" fill="none" stroke="#8A5A14" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"/>
    </>
  ),
  calm: (
    <>
      <circle cx="200" cy="215" r="150" fill="none" stroke="#9DBDB0" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" opacity="0.5"/>
      <circle cx="200" cy="215" r="170" fill="none" stroke="#9DBDB0" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" opacity="0.3"/>
    </>
  ),
};

function stateSvg(state: MascotState) {
  const s = state === 'idle' ? 'hello' : state;
  const arms = BOT_ARMS[s];
  const eyes = s === 'hello' ? EYES_HELLO : s === 'listening' ? EYES_LISTENING : s === 'thinking' ? EYES_THINKING : s === 'happy' || s === 'celebrate' ? EYES_HAPPY : EYES_CALM_HAPPY;
  const mouth = s === 'hello' ? MOUTH_HELLO : s === 'listening' ? MOUTH_LISTENING : s === 'thinking' ? MOUTH_THINKING : s === 'happy' || s === 'celebrate' ? MOUTH_HAPPY : MOUTH_CALM;
  const headTransform = s === 'thinking' ? 'rotate(-6 200 230)' : 'rotate(0 200 230)';
  const extra = EXTRA[s] ?? null;

  return (
    <>
      {extra}
      {COMMON_SHADOW}
      <g id="bot" transform="translate(0 -10)">
        {arms}
        {BODY}
        <g id="head" transform={headTransform}>
          {HEAD_BASE}
          {eyes}
          {mouth}
        </g>
      </g>
    </>
  );
}

export function MascotBot({ state = 'idle', size = 160, className }: MascotBotProps) {
  return (
    <div id="mascot" className={cn('mascot', `state-${state === 'idle' ? 'hello' : state}`, className)}>
      <svg viewBox="0 0 400 400" width={size} height={size} aria-hidden="true">
        {stateSvg(state)}
      </svg>
    </div>
  );
}
