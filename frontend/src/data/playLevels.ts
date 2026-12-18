// Play Mode — Level System Data
// 18 playful levels mapped 1:1 to the unified 18-lesson Learn+Play content ladder.
// Same content, two modes: Learn teaches it, Play lets you practice + prove it.

export type PlayTaskType =
  | 'articulation'
  | 'clarity'
  | 'conversation'
  | 'eye_contact'
  | 'voice'
  | 'structure'
  | 'listening'
  | 'habits'
  | 'storytelling'
  | 'humor'
  | 'composure'
  | 'pressure';

export interface PlayTask {
  type: PlayTaskType;
  durationSec: number;
  title: string;
  instruction: string;
}

export type GameKind =
  | 'karaoke'
  | 'swipe_quiz'
  | 'pitch_builder'
  | 'posture_hold'
  | 'say_three_ways'
  | 'drag_order'
  | 'listening_quiz'
  | 'filler_hunt'
  | 'breathing'
  | 'curveball';

export type CameraMode = 'none' | 'live' | 'record';

export interface QuizItem {
  text: string;
  answer: boolean;
  explain: string;
}

export interface OrderItem {
  id: string;
  label: string;
  hint: string;
}

export interface ChoiceItem {
  text: string;
  correct?: boolean;
}

export interface PlayGame {
  kind: GameKind;
  label: string;
  summary: string;
  camera: CameraMode;
  needsMic: boolean;
  speakSeconds: number;
  phrases?: string[];
  quiz?: QuizItem[];
  order?: OrderItem[];
  choices?: ChoiceItem[];
  prompt?: string;
  fillers?: string;
  emotions?: string[];
  topics?: string[];
  challenges?: string[];
  howToPlay?: string;
}

export interface PlayGuide {
  confidence: string;
  steps: string[];
  example: string;
}

export interface ScorePart {
  label: string;
  points: number;
  max: number;
  detail: string;
}

export interface ScoreBreakdown {
  total: number;
  parts: ScorePart[];
}

export interface PlayLevel {
  id: string;
  level: number;
  title: string;
  tagline: string;
  category: string;
  emoji: string;
  difficulty: number;
  prompt: string;
  task: PlayTask;
  game: PlayGame;
  guide?: PlayGuide;
  durationTargetSec: number;
  focusMetrics: string[];
  unlockAfterScore: number;
  xpReward: number;
  badge: string;
}

export interface QuickQuiz {
  question: string;
  options: string[];
  answerIndex: number;
  explain: string;
}

export const PLAY_LEVELS: PlayLevel[] = [
  // ---------------- EASY (1-5) ----------------
  {
    id: 'level-calm-grounded',
    level: 1,
    title: 'Calm & Grounded',
    tagline: 'Reset your nerves before you speak',
    category: 'Easy - Calm',
    emoji: '🌿',
    difficulty: 1,
    prompt: 'Before confidence comes calm. Turn your camera on, breathe slow, and let Mochi coach your posture in real time. This is your pre-speaking power-up.',
    task: { type: 'composure', durationSec: 45, title: 'Calm Reset', instruction: 'Camera on. Breathe in for 4, out for 6. Follow the live posture tips and say one calm line out loud.' },
    game: {
      kind: 'breathing',
      label: 'Calm Sync Mission',
      summary: 'Live camera + breathing game: sync your breaths, hit the beats, and follow real-time coach tips to unlock calm power.',
      camera: 'live',
      needsMic: true,
      speakSeconds: 45,
      prompt: 'Sync with the circle, tap each breath change, and follow the live coach tips on camera. Then say one calm line.',
      challenges: [
        'Are you sitting straight? Gently lift your chest and sit tall.',
        'Drop your shoulders down — unclench them.',
        'Chin level. Look softly ahead, not down.',
        'Hands relaxed on your lap. No tight fists.',
        'Breathe out slowly. Face soft. You are ready.',
      ],
    },
    durationTargetSec: 45,
    focusMetrics: ['calm', 'breathing', 'presence'],
    unlockAfterScore: 60,
    xpReward: 40,
    badge: 'Calm Starter',
  },
  {
    id: 'level-build-confidence',
    level: 2,
    title: 'Build Your Confidence',
    tagline: 'Myth-buster: what actually builds confidence?',
    category: 'Easy - Confidence',
    emoji: '⚡',
    difficulty: 2,
    prompt: 'Confidence is built, not found. Beat the myth-buster game: spot the real power moves fast, keep your streak alive, and don\'t lose your hearts.',
    task: { type: 'conversation', durationSec: 60, title: 'Confidence Power-Up', instruction: 'Play the myth-buster: decide fast — power move or trap? Keep your streak and protect your 3 hearts.' },
    game: {
      kind: 'swipe_quiz',
      label: 'Myth-Buster Blitz',
      summary: 'A fast card game: spot real confidence power moves, dodge the traps, keep your streak alive.',
      camera: 'none',
      needsMic: false,
      speakSeconds: 0,
      quiz: [
        { text: 'Confidence grows when I try something and succeed at it.', answer: true, explain: 'Yes — mastery experience is the strongest confidence builder.' },
        { text: 'I should wait until I feel 100% ready before speaking.', answer: false, explain: 'Trap. Waiting feeds fear. Small action builds confidence.' },
        { text: 'Seeing someone like me succeed can boost my confidence.', answer: true, explain: 'Yes — real examples show it is possible for you too.' },
        { text: 'One mistake means I am bad at speaking forever.', answer: false, explain: 'Trap. A mistake is practice data, not your identity.' },
        { text: 'Slow breathing and a pause can calm nerves before speaking.', answer: true, explain: 'Yes — managing nerves is a skill you can practice.' },
        { text: 'Comparing today with my past self helps me see progress.', answer: true, explain: 'Yes — reflection builds real confidence.' },
        { text: 'I need to be perfect to sound confident.', answer: false, explain: 'Trap. Clear and real beats perfect.' },
        { text: 'Avoiding speaking keeps me safe and confident.', answer: false, explain: 'Trap. Avoiding shrinks confidence; trying grows it.' },
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['confidence', 'mindset'],
    unlockAfterScore: 55,
    xpReward: 50,
    badge: 'Confidence Spark',
  },
  {
    id: 'level-1',
    level: 3,
    title: 'Tongue Twisters',
    tagline: 'Warm up your mouth like a game boss',
    category: 'Easy - Articulation',
    emoji: '🗣️',
    difficulty: 3,
    prompt: 'Warm up your voice before you speak. Read tongue twisters slow, then fast. Clear beats messy — and comebacks count.',
    task: { type: 'articulation', durationSec: 45, title: 'Twist & Speak', instruction: 'Say at least five tongue twisters out loud — slow first, then faster. The words stay on screen.' },
    game: {
      kind: 'karaoke',
      label: 'Tongue Twister Karaoke',
      summary: 'A playful warm-up: read, speed up, and beat the tongue-twist boss.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 45,
      phrases: [
        'Unique New York',
        'Red lorry, yellow lorry',
        'I scream, you scream, we all scream for ice cream',
        'She sells seashells by the seashore',
        'Peter Piper picked a peck of pickled peppers',
        'How much wood would a woodchuck chuck',
        'Six sleek swans swam swiftly south',
      ],
      prompt: 'Beat the tongue-twist boss: say at least five lines. Start slow, then go faster.',
      challenges: [
        'Do one line super slow — every word crystal clear.',
        'Do one line faster without tripping.',
        'Smile while you speak (it relaxes your mouth).',
        'Finish your clearest line with a confident pause.',
        'Try your hardest line twice — your comeback take counts.',
      ],
    },
    durationTargetSec: 45,
    focusMetrics: ['clarity', 'articulation'],
    unlockAfterScore: 58,
    xpReward: 50,
    badge: 'Twister Tongue',
  },
  {
    id: 'level-2',
    level: 4,
    title: 'The 7 Cs of Communication',
    tagline: 'Make every word count',
    category: 'Easy - Clarity',
    emoji: '✅',
    difficulty: 4,
    prompt: 'Play the 7 Cs check: spot which lines are clear, complete and kind — and which ones are messy.',
    task: { type: 'clarity', durationSec: 30, title: 'Seven-Check', instruction: 'Judge each line by the 7 Cs: clear, complete, concrete, correct, concise, considerate, courteous.' },
    game: {
      kind: 'swipe_quiz',
      label: '7 Cs Swipe Quest',
      summary: 'Quick picks: is this message clean or confusing?',
      camera: 'none',
      needsMic: false,
      speakSeconds: 0,
      quiz: [
        { text: '"The meeting is at 3 PM in Room 2."', answer: true, explain: 'Clear, concrete and correct.' },
        { text: '"We should maybe do something soon-ish, if that works?"', answer: false, explain: 'Vague and unsure — fails clarity and concision.' },
        { text: '"Your report was late again because you never plan."', answer: false, explain: 'Blames the person — not courteous or considerate.' },
        { text: '"I will send the draft by Friday and flag the two open questions."', answer: true, explain: 'Complete, concrete and courteous.' },
        { text: '"Our app is better than theirs, obviously."', answer: false, explain: 'No evidence — not concrete or correct.' },
        { text: '"Quick recap: one goal, two owners, three deadlines."', answer: true, explain: 'Concise, clear and complete.' },
        { text: '"Can you repeat that? I zoned out."', answer: false, explain: 'Honest, but not considerate.' },
      ],
    },
    durationTargetSec: 30,
    focusMetrics: ['clarity', 'structure'],
    unlockAfterScore: 60,
    xpReward: 55,
    badge: 'Seven-C Master',
  },
  {
    id: 'level-3',
    level: 5,
    title: 'Starting a Conversation',
    tagline: 'Skip the boring small talk',
    category: 'Easy - Connection',
    emoji: '👋',
    difficulty: 5,
    prompt: 'Your mission: open a real conversation. Use a "me-too" moment, a unique compliment, or a simple opinion question — warm, curious, human.',
    task: { type: 'conversation', durationSec: 60, title: 'Open Strong', instruction: 'Start a conversation with a real opener and keep it warm for 60 seconds. No boring small talk.' },
    game: {
      kind: 'pitch_builder',
      label: 'Pick the Opener',
      summary: 'Choose the warmest opener, then run a friendly 60-second conversation mission.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      choices: [
        { text: '"I loved your talk on habits — what made you start?"', correct: true },
        { text: '"So... what do you do?"' },
        { text: '"You look tired. Long week?"' },
      ],
      prompt: 'Deliver the opener out loud, then complete the conversation mission. Warm, curious, and specific.',
      challenges: [
        'Open with a question nobody can answer in one word.',
        'Use their name once, naturally.',
        'Share a "me too" moment in a single sentence.',
        'Give a unique compliment about something they did or chose.',
        'End by asking for a story, not a yes/no answer.',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['confidence', 'connection'],
    unlockAfterScore: 55,
    xpReward: 60,
    badge: 'Conversation Opener',
  },

  // ---------------- MEDIUM (6-12) ----------------
  {
    id: 'level-4',
    level: 6,
    title: 'Eye Contact & Body Language',
    tagline: 'Presence speaks before you do',
    category: 'Medium - Presence',
    emoji: '👀',
    difficulty: 6,
    prompt: 'Your body talks first. Sit tall, soften your shoulders, keep your chin level, and hold steady eye contact. Calm presence = confidence.',
    task: { type: 'eye_contact', durationSec: 32, title: 'Tall & Clear', instruction: 'Hold each posture cue for 8 seconds — tall spine, shoulders down, chin level, feet planted.' },
    game: {
      kind: 'posture_hold',
      label: 'Presence Power-Up',
      summary: 'Four posture checkpoints. Record your take so you can review your presence.',
      camera: 'record',
      needsMic: false,
      speakSeconds: 32,
      prompt: 'Power up your presence: breathe, reset, then hold each cue steady. Record yourself holding tall so you can see your confidence.',
      challenges: [
        'Sit tall — imagine a string lifting the crown of your head.',
        'Let your shoulders drop away from your ears.',
        'Keep your chin level and your face soft (friendly, not frozen).',
        'Plant both feet and keep your hands visible and still.',
      ],
    },
    durationTargetSec: 45,
    focusMetrics: ['eye contact', 'posture', 'confidence'],
    unlockAfterScore: 58,
    xpReward: 65,
    badge: 'Presence Pro',
  },
  {
    id: 'level-5',
    level: 7,
    title: 'Voice 3P — Pitch, Pace, Pause',
    tagline: 'Make your voice play, not panic',
    category: 'Medium - Voice',
    emoji: '🎵',
    difficulty: 7,
    prompt: 'Play with your voice: pitch, pace, pause — plus energy, volume and a smile. Your voice is an instrument.',
    task: { type: 'voice', durationSec: 60, title: 'Three-P Tune', instruction: 'Use the 3 Ps for 60 seconds: vary pitch, keep a steady pace, and pause before important words.' },
    game: {
      kind: 'say_three_ways',
      label: 'Voice Remix',
      summary: 'Say one line three ways, then run a fun voice workout with energy and pace.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      emotions: ['Happy 😄', 'Calm 😌', 'Confident 😎'],
      prompt: 'Remix the same line three ways, then run the voice workout. Smile — your voice can hear it.',
      challenges: [
        'Say the same sentence in three emotions (happy, calm, confident).',
        'Pause for a full second before your key word.',
        'Speed up for excitement, then slow down for the important point.',
        'Drop your pitch on the final word to sound sure.',
        'Finish with one line full of energy (but still clear).',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['pitch', 'pacing', 'pauses'],
    unlockAfterScore: 61,
    xpReward: 70,
    badge: 'Voice Artist',
  },
  {
    id: 'level-6',
    level: 8,
    title: 'PREP — Structure Your Answer',
    tagline: 'Point, Reason, Example, Point',
    category: 'Medium - Structure',
    emoji: '🧩',
    difficulty: 8,
    prompt: 'Build a sharp answer like a puzzle: Point, Reason, Example, Point. No rambling — just a clean, confident answer.',
    task: { type: 'structure', durationSec: 60, title: 'PREP Answer', instruction: 'Answer with PREP: Point, Reason, Example, Point. About 60 seconds.' },
    game: {
      kind: 'drag_order',
      label: 'Build the Answer',
      summary: 'Tap the PREP cards into the right order, then deliver your answer.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      order: [
        { id: 'point', label: 'Point', hint: 'State your answer in one line.' },
        { id: 'reason', label: 'Reason', hint: 'Explain why you think it.' },
        { id: 'example', label: 'Example', hint: 'Give one concrete proof.' },
        { id: 'point2', label: 'Point again', hint: 'Restate the answer, stronger.' },
      ],
      prompt: 'Answer out loud: "Should remote work be the default?" Use PREP and beat the ramble monster.',
      challenges: [
        'Give your Point in one sentence — no warm-up.',
        'Back it with one Reason, not three.',
        'Add one concrete Example (a number or a real moment).',
        'Restate the Point in different words.',
        'Bonus round: do it again in 20 seconds — tighter.',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['structure', 'clarity'],
    unlockAfterScore: 64,
    xpReward: 75,
    badge: 'PREP Master',
  },
  {
    id: 'level-7',
    level: 9,
    title: 'Listen Like a Pro',
    tagline: 'Hear people, not just words',
    category: 'Medium - Listening',
    emoji: '👂',
    difficulty: 9,
    prompt: 'Listening is a confidence superpower. Spot the responses that truly listen, then echo a real conversation back with empathy.',
    task: { type: 'listening', durationSec: 60, title: 'Echo & Empathize', instruction: 'Retell a recent conversation, echo a key phrase, and show you understood the feeling. 60 seconds.' },
    game: {
      kind: 'listening_quiz',
      label: 'Listen Like a Pro',
      summary: 'Spot the response that actually listens, then try your own echo out loud.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      quiz: [
        { text: '"So what I hear is: you felt rushed when the deadline moved."', answer: true, explain: 'Reflects the feeling and the fact.' },
        { text: '"Anyway, back to my point..."', answer: false, explain: 'Steamrolls the other person.' },
        { text: '"That happened to me too — one time I..."', answer: false, explain: 'Turns the focus back to you.' },
        { text: '"You said the client kept changing scope. That sounds exhausting."', answer: true, explain: 'Echoes their words and names the feeling.' },
        { text: '"You are overreacting."', answer: false, explain: 'Dismisses the feeling.' },
      ],
      prompt: 'Echo a real recent conversation, then cover the listening challenges — 60 seconds.',
      challenges: [
        'Summarise what the other person said in one line.',
        'Echo one exact phrase they used.',
        'Name their feeling out loud.',
        'Ask one follow-up that goes deeper.',
        'Hold your own opinion until the very end (hard mode!).',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['listening', 'empathy'],
    unlockAfterScore: 67,
    xpReward: 80,
    badge: 'Active Listener',
  },
  {
    id: 'level-8',
    level: 10,
    title: 'Five Habits to Stop',
    tagline: 'Drop what holds you back',
    category: 'Medium - Habits',
    emoji: '🚫',
    difficulty: 10,
    prompt: 'Name one habit that holds you back — and replace it with a power move. Small change, big confidence.',
    task: { type: 'habits', durationSec: 60, title: 'Habit Break', instruction: 'Name one habit you are dropping and the replacement behaviour you will use. 60 seconds, honest and direct.' },
    game: {
      kind: 'filler_hunt',
      label: 'Habit Spotter',
      summary: 'Spot the weak habit in the sentence, then commit to your replacement move.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      fillers: 'So, um, I basically think, like, maybe I should, uh, kind of start, you know, soon-ish.',
      prompt: 'Hunt the weak words, then say your habit-break plan out loud. One habit, one replacement.',
      challenges: [
        'Name the habit you are dropping in five words or fewer.',
        'Say the exact moment it usually shows up.',
        'Describe the cost — who it hurts and how.',
        'State the replacement behaviour as one clear action.',
        'Say your commitment line once, strong and clean.',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['self-awareness', 'confidence'],
    unlockAfterScore: 70,
    xpReward: 85,
    badge: 'Habit Breaker',
  },
  {
    id: 'level-clean-speech',
    level: 11,
    title: 'Clean Speech',
    tagline: 'Replace fillers with power pauses',
    category: 'Medium - Clean Speech',
    emoji: '✂️',
    difficulty: 11,
    prompt: 'Fillers happen when your brain runs ahead of your mouth. The fix is simple: pause instead. Clean speech sounds calm and confident.',
    task: { type: 'habits', durationSec: 60, title: 'Clean Speech', instruction: 'Explain something clearly with as few fillers as you can. Replace fillers with pauses.' },
    game: {
      kind: 'karaoke',
      label: 'Clean Speech Challenge',
      summary: 'Read the clean lines out loud — no um, no like, just clear pauses.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      phrases: [
        'My main point is simple.',
        'The reason this matters is clear.',
        'Here is one example that proves it.',
        'Let me pause and think for a second.',
        'To sum up, this is what I recommend.',
      ],
      prompt: 'Say each line cleanly. When you feel an "um" coming, pause instead. Pauses sound confident.',
      challenges: [
        'Say one line with zero fillers.',
        'Replace a filler with a silent pause (count 1 in your head).',
        'Slow down on the most important word.',
        'Finish a sentence and stop — no extra "so yeah".',
        'Deliver your cleanest line like you mean it.',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['clarity', 'pacing', 'confidence'],
    unlockAfterScore: 72,
    xpReward: 85,
    badge: 'Clean Speaker',
  },
  {
    id: 'level-steady-pace',
    level: 12,
    title: 'Steady Pace',
    tagline: 'Find the pace that lands',
    category: 'Medium - Pace',
    emoji: '⏱️',
    difficulty: 12,
    prompt: 'Not too fast, not too slow. A steady pace (around 130–170 words per minute) makes you easy to follow and calm to hear.',
    task: { type: 'voice', durationSec: 60, title: 'Steady Pace', instruction: 'Explain something at an even pace. Pause on key points. No rushing.' },
    game: {
      kind: 'say_three_ways',
      label: 'Pace Meter',
      summary: 'Say the same line slow, steady, and energized — then lock in your best pace.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      emotions: ['Slow & Clear 🐢', 'Steady & Natural 🚶', 'Energized & Sharp ⚡'],
      prompt: 'Try three paces. Then deliver your message at a steady, easy pace with pauses on key points.',
      challenges: [
        'Say one line slowly and clearly.',
        'Say one line at a steady, natural pace.',
        'Add energy without speeding up into a blur.',
        'Pause right before your key point.',
        'Finish at a calm pace — land the last word.',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['pacing', 'clarity', 'pauses'],
    unlockAfterScore: 73,
    xpReward: 85,
    badge: 'Pace Master',
  },

  // ---------------- HARD (13-18) ----------------
  {
    id: 'level-9',
    level: 13,
    title: 'Storytelling with CAR',
    tagline: 'Conflict, Action, Result',
    category: 'Hard - Storytelling',
    emoji: '📖',
    difficulty: 13,
    prompt: 'Tell one sharp story with CAR: Conflict, Action, Result. (Interview version: STAR = Situation, Task, Action, Result.) One arc, no side quests.',
    task: { type: 'storytelling', durationSec: 90, title: 'CAR Story', instruction: 'Tell a personal story with a clear Conflict, the Action you took, and the Result. 90 seconds.' },
    game: {
      kind: 'drag_order',
      label: 'Story Puzzle',
      summary: 'Order the CAR cards, then tell your 90-second story like a mini movie.',
      camera: 'record',
      needsMic: true,
      speakSeconds: 90,
      order: [
        { id: 'conflict', label: 'Conflict', hint: 'What went wrong or what was at stake?' },
        { id: 'action', label: 'Action', hint: 'What did you actually do?' },
        { id: 'result', label: 'Result', hint: 'How did it end, and what changed?' },
      ],
      prompt: 'Tell one personal story — Conflict → Action → Result. Make it feel like a mini movie in 90 seconds.',
      challenges: [
        'Open with the conflict in one sentence (hook!).',
        'Raise the stakes — what did you stand to lose?',
        'Describe the one action you took.',
        'Give the result with a concrete detail.',
        'End on what changed in you (the hero moment).',
      ],
    },
    durationTargetSec: 90,
    focusMetrics: ['storytelling', 'structure', 'pacing'],
    unlockAfterScore: 75,
    xpReward: 100,
    badge: 'CAR Storyteller',
  },
  {
    id: 'level-10',
    level: 14,
    title: 'Using Humor',
    tagline: 'Be memorable, not forced',
    category: 'Hard - Humor',
    emoji: '😄',
    difficulty: 14,
    prompt: 'Add one light, relatable funny line to a story. Read the room, never punch down, and keep it short. Warm beats loud.',
    task: { type: 'humor', durationSec: 60, title: 'Light Touch', instruction: 'Tell a short story and land one light, relatable funny line. Warm, never mean. 60 seconds.' },
    game: {
      kind: 'pitch_builder',
      label: 'Pick the Punchline',
      summary: 'Choose the line that lands warm, then deliver it like a natural.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      choices: [
        { text: '"I have the confidence of a browser with 47 tabs open."', correct: true },
        { text: '"You would know — you are basically the expert at failing."' },
        { text: '"Laugh. That was a joke."' },
      ],
      prompt: 'Pick the warm punchline, deliver it, then build a tiny story around it. Keep it human.',
      challenges: [
        'Set up the story in two sentences.',
        'Land one self-deprecating line — never target someone else.',
        'Pause after the punchline and let it breathe.',
        'Keep a straight face for one beat (comic timing!).',
        'Bring it back to a warm, human point.',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['tone', 'timing', 'likability'],
    unlockAfterScore: 76,
    xpReward: 105,
    badge: 'Warm Wit',
  },
  {
    id: 'level-11',
    level: 15,
    title: 'Staying Calm in Conflict',
    tagline: "Respond, don't react",
    category: 'Hard - Composure',
    emoji: '🧊',
    difficulty: 15,
    prompt: 'When things get tense, calm is your power move. Turn camera on, breathe, and let Mochi coach your posture while you prepare your calm response.',
    task: { type: 'composure', durationSec: 90, title: 'Calm Response', instruction: 'Camera on. Breathe, follow the live coach tips, then deliver one clear boundary. 90 seconds.' },
    game: {
      kind: 'breathing',
      label: 'Calm & Grounded',
      summary: 'Live camera + breathing: calm your body, then deliver your boundary.',
      camera: 'live',
      needsMic: true,
      speakSeconds: 90,
      prompt: 'Calm your body first with the live coach, then say the tough line calmly. 4P: Pause, Process, Plan, Proceed.',
      challenges: [
        'Sit tall and relax your shoulders before you answer.',
        'Chin level — look steady, not aggressive.',
        'Pause for three full seconds before you answer.',
        'State your boundary once — no justifying.',
        'Offer one next step that keeps the peace.',
      ],
    },
    durationTargetSec: 90,
    focusMetrics: ['composure', 'calm', 'boundaries'],
    unlockAfterScore: 80,
    xpReward: 115,
    badge: 'Conflict Cool',
  },
  {
    id: 'level-12',
    level: 16,
    title: 'Thinking Fast Under Pressure',
    tagline: 'Think fast, stay clear',
    category: 'Hard - Pressure',
    emoji: '⚡',
    difficulty: 16,
    prompt: 'A surprise topic. Take a 3-second pause, use 3-2-1 (3 steps, 2 examples, 1 takeaway), and if you stumble — restart clean.',
    task: { type: 'pressure', durationSec: 90, title: 'Fast & Clear', instruction: 'Take a 3-second pause, then speak on the spot using the 3-2-1 rule. Stay calm and keep one solid point.' },
    game: {
      kind: 'curveball',
      label: 'Curveball Roulette',
      summary: 'Spin for a surprise topic, get 5 seconds, then answer on the spot.',
      camera: 'record',
      needsMic: true,
      speakSeconds: 90,
      topics: [
        'A skill you learned the hard way',
        'The best advice you ignored',
        'A tiny habit that changed your day',
        'Something you changed your mind about',
        'A moment you had to think fast',
        'The most useful thing in your bag',
      ],
      prompt: 'Answer the curveball, then run the pressure challenges. One solid point beats a perfect speech.',
      challenges: [
        'Pause three seconds — do not fill the silence (power move).',
        'Give three quick steps on the topic.',
        'Name two types or examples.',
        'Close with one solid takeaway.',
        'If you stumble, restart with one clean sentence — no apology.',
      ],
    },
    durationTargetSec: 90,
    focusMetrics: ['spontaneity', 'composure', 'clarity'],
    unlockAfterScore: 82,
    xpReward: 120,
    badge: 'Pressure Thinker',
  },
  {
    id: 'level-pitch-command',
    level: 17,
    title: 'Pitch Command',
    tagline: 'Sell your idea in under a minute',
    category: 'Hard - Pitch',
    emoji: '🎯',
    difficulty: 17,
    prompt: 'Your elevator pitch: Who, What, Why, Ask. Short, sharp, confident. You are not begging — you are offering value.',
    task: { type: 'structure', durationSec: 60, title: 'Pitch Builder', instruction: 'Deliver a short pitch in under a minute: Who, What, Why, Ask.' },
    game: {
      kind: 'pitch_builder',
      label: 'Pitch Builder',
      summary: 'Pick the strongest pitch opening, then deliver your own 60-second pitch.',
      camera: 'none',
      needsMic: true,
      speakSeconds: 60,
      choices: [
        { text: '"I help students speak clearly, so they feel confident in interviews."', correct: true },
        { text: '"So, um, I kind of do this thing, it is hard to explain..."' },
        { text: '"Everyone needs this, trust me, it is the best."' },
      ],
      prompt: 'Build your pitch out loud: Who you help, What you do, Why it matters, and your Ask.',
      challenges: [
        'Say WHO you are / who you help in one line.',
        'Say WHAT you do in simple words.',
        'Say WHY it matters (the real benefit).',
        'End with a clear ASK (one action).',
        'Deliver the whole pitch in under 60 seconds — confident finish.',
      ],
    },
    durationTargetSec: 60,
    focusMetrics: ['structure', 'confidence', 'clarity'],
    unlockAfterScore: 84,
    xpReward: 130,
    badge: 'Pitch Pro',
  },
  {
    id: 'level-full-command',
    level: 18,
    title: 'Full Command',
    tagline: 'The final boss — bring it all together',
    category: 'Hard - Mastery',
    emoji: '👑',
    difficulty: 18,
    prompt: 'Final boss: a full mock interview answer. First impression, structure, strong close. This is everything you trained — in one confident performance.',
    task: { type: 'pressure', durationSec: 90, title: 'Boss Battle', instruction: 'Give a full interview-style answer: strong opening, structured middle, confident close. 90 seconds.' },
    game: {
      kind: 'drag_order',
      label: 'Boss Battle Plan',
      summary: 'Order your winning interview moves, then deliver the full answer on camera.',
      camera: 'record',
      needsMic: true,
      speakSeconds: 90,
      order: [
        { id: 'open', label: 'First impression', hint: 'Calm, clear opening line.' },
        { id: 'structure', label: 'Structured answer', hint: 'Use PREP/CAR to make your point.' },
        { id: 'close', label: 'Strong close', hint: 'End with confidence and a clear takeaway.' },
      ],
      prompt: 'Boss battle: answer "Tell me about yourself" with a strong opening, structured middle, and confident close.',
      challenges: [
        'Start with a calm, confident first line (no "um").',
        'Use a clear structure (PREP or CAR) in the middle.',
        'Show one real example or strength.',
        'Keep steady pace and eye contact.',
        'End with a strong close — one clear takeaway.',
      ],
    },
    durationTargetSec: 90,
    focusMetrics: ['confidence', 'structure', 'presence'],
    unlockAfterScore: 86,
    xpReward: 160,
    badge: 'Future You',
  },
];

/**
 * One quick self-check question per level. Simple, single-answer, and
 * clearly explained, so every level feels equally easy to engage with.
 */
export const LEVEL_QUICK_QUIZZES: Record<string, QuickQuiz> = {
  'level-calm-grounded': {
    question: 'What helps calm nerves before you speak?',
    options: ['Rush through your lines', 'Slow breathing with pauses', 'Look at your phone', 'Avoid the camera'],
    answerIndex: 1,
    explain: 'Slow breathing and pauses reduce tension before you speak.',
  },
  'level-build-confidence': {
    question: 'What actually builds confidence?',
    options: ['Waiting until you feel ready', 'Trying and succeeding', 'Comparing yourself with others', 'Avoiding challenges'],
    answerIndex: 1,
    explain: 'Mastery experience is the strongest confidence builder.',
  },
  'level-1': {
    question: 'How should you practice tongue twisters?',
    options: ['Rush through them fast', 'Say them slow first, then faster', 'Skip them', 'Practice only in your head'],
    answerIndex: 1,
    explain: 'Slow first, then faster builds articulation without strain.',
  },
  'level-2': {
    question: 'Which is NOT one of the 7 Cs?',
    options: ['Clear', 'Complete', 'Complicated', 'Concrete'],
    answerIndex: 2,
    explain: 'Complicated is not part of the 7 Cs.',
  },
  'level-3': {
    question: 'What is a good opening line?',
    options: ['I do not care about you', 'A warm, specific observation', 'Your hair is nice', 'A long speech about the weather'],
    answerIndex: 1,
    explain: 'A warm, specific observation starts a real conversation.',
  },
  'level-4': {
    question: 'What posture cue shows alert and relaxed presence?',
    options: ['Looking down', 'Chin level with relaxed shoulders', 'Crossed arms', 'Leaning forward all the time'],
    answerIndex: 1,
    explain: 'Chin level and relaxed shoulders signal alertness without tension.',
  },
  'level-5': {
    question: 'What is "Pause" in the 3 Ps?',
    options: ['Speaking faster', 'Stopping briefly before key words', 'Lowering your volume', 'Avoiding difficult words'],
    answerIndex: 1,
    explain: 'Pausing before key words adds clarity.',
  },
  'level-6': {
    question: 'What does the R in PREP stand for?',
    options: ['Rapid', 'Reason', 'Repeat', 'Relax'],
    answerIndex: 1,
    explain: 'Reason supports the Point.',
  },
  'level-7': {
    question: 'What does echoing a key phrase show?',
    options: ['You repeated it', 'You misunderstood', 'You criticized the speaker', 'You ignored the message'],
    answerIndex: 0,
    explain: 'Echoing proves you understood.',
  },
  'level-8': {
    question: 'Which habit should you drop?',
    options: ['Interrupting others', 'Speaking too fast', 'Checking your phone', 'Avoiding eye contact'],
    answerIndex: 1,
    explain: 'Speaking too fast is a habit that hurts clarity.',
  },
  'level-clean-speech': {
    question: 'Which word is a filler?',
    options: ['"um"', '"very"', '"please"', '"because"'],
    answerIndex: 0,
    explain: '"um" is a filler word.',
  },
  'level-steady-pace': {
    question: 'What should you do with your pace?',
    options: ['Rush through the points', 'Keep an even pace and pause on key points', 'Speak as fast as possible', 'Stop between sentences'],
    answerIndex: 1,
    explain: 'An even pace with pauses on key points is steady.',
  },
  'level-9': {
    question: 'What does CAR stand for in a story?',
    options: ['Conflict, Action, Result', 'Cause, Affect, Result', 'Context, Approach, Resolution', 'Challenge, Approach, Outcome'],
    answerIndex: 0,
    explain: 'Conflict, Action, Result is the story structure.',
  },
  'level-10': {
    question: 'What should a light joke do?',
    options: ['Mock someone', 'Be warm and relatable', 'Say anything at any time', 'Stay completely silent'],
    answerIndex: 1,
    explain: 'Warm, relatable humor is safe and engaging.',
  },
  'level-11': {
    question: 'What helps when you are in conflict?',
    options: ['Respond immediately', 'Breathe, follow coach tips, then speak clearly', 'Walk away', 'Raise your voice'],
    answerIndex: 1,
    explain: 'Breathe, follow coach tips, then speak clearly de-escalates.',
  },
  'level-12': {
    question: 'What does the 3-2-1 rule suggest?',
    options: ['Think for 3 seconds, pause 2, then speak', 'Think for 3 minutes', 'No thinking, then speak', 'Speak immediately'],
    answerIndex: 0,
    explain: 'A short think, a pause, then a clear point.',
  },
  'level-pitch-command': {
    question: 'What is the last step of a pitch?',
    options: ['Ask', 'Present', 'Thank', 'End'],
    answerIndex: 0,
    explain: 'Asking is the final step of a pitch.',
  },
  'level-full-command': {
    question: 'A strong interview answer needs?',
    options: ['Strong opening, structured middle, confident close', 'One long sentence', 'No structure', 'Talking only about yourself'],
    answerIndex: 0,
    explain: 'A strong opening, structured middle, and confident close wins.',
  },
};


/**
 * Step-by-step coaching, written for confidence — not grammar. Each level tells
 * the player exactly what to do, gives a model answer, and names the real-life
 * confidence outcome.
 */
const LEVEL_GUIDES: Record<number, PlayGuide> = {
  1: {
    confidence: 'Calm your body before you speak so nerves do not take over.',
    steps: [
      'Follow the breathing circle: in for 4, out for 6.',
      'Drop your shoulders and sit tall.',
      'Pause for one beat before your first word.',
      'Say one calm line out loud — slow and clear.',
    ],
    example: 'Breathe in... breathe out... "I am calm, and I am ready to speak."',
  },
  2: {
    confidence: 'Build confidence by taking small actions, not by waiting to feel ready.',
    steps: [
      'Read each statement on the card.',
      'Tap "Builds confidence" or "Does not".',
      'Read the reason — that is your mindset tip.',
      'Finish all cards to lock in your confidence spark.',
    ],
    example: '"I do not need to be perfect. One small try is how confidence grows."',
  },
  3: {
    confidence: 'Warm up your voice so nerves do not turn into mumbling or rushing.',
    steps: [
      'Take one slow breath in, then out — calm start.',
      'Read each twister out loud (the list stays on screen).',
      'Go slow first, then speed up like a game round.',
      'Do a redo if you trip — your comeback take counts.',
    ],
    example: 'Slow: "Unique New York." Faster: "Unique New York, Unique New York." Clear beats fast.',
  },
  4: {
    confidence: 'Say what you mean in one clean shot, so you stop second-guessing yourself.',
    steps: [
      'Read the sentence on the card.',
      'Tap "Fits" if it follows the 7 Cs, or "Not quite" if it breaks them.',
      'Read the one-line reason — that is your quick lesson.',
      'Finish all seven cards to score your clarity streak.',
    ],
    example: '"I will send the draft by Friday and flag two open questions." — clear, concrete, courteous.',
  },
  5: {
    confidence: 'Start a conversation without waiting until you feel ready.',
    steps: [
      'Pick the warmest opener from the three choices.',
      'Say it out loud in your own voice — it does not have to be perfect.',
      'Cover the five mission challenges; tap each one as you do it.',
      'Use the full 60 seconds. Pauses are allowed.',
    ],
    example: '"Hey, I loved your talk on habits — what made you start? I tried building one too, and mine died by Thursday."',
  },
  6: {
    confidence: 'Feel calm and look steady, even when you feel watched.',
    steps: [
      'Check the camera preview (or use the tall-meter).',
      'Hold each checkpoint for 8 seconds — one cue at a time.',
      'Keep breathing; do not freeze or lock your jaw.',
      'Finish all four to lock in your presence power-up.',
    ],
    example: 'In your head: "Tall spine. Shoulders down. Chin level. Feet planted." One cue at a time.',
  },
  7: {
    confidence: 'Sound like you believe yourself — pitch, pace and pause working for you.',
    steps: [
      'Read the line and pick the emotion it asks for.',
      'Say the same line happy, then calm, then confident.',
      'Run the voice workout for 60 seconds and tap each challenge as you do it.',
      'End with one strong line — clear and full of energy.',
    ],
    example: '"I am fine, thanks for asking." Happy: lift pitch. Calm: slow down. Confident: drop pitch on "fine" and pause.',
  },
  8: {
    confidence: 'Answer on the spot without rambling or over-explaining.',
    steps: [
      'Tap the PREP cards into the right order.',
      'Read the question on screen.',
      'Answer out loud: Point, Reason, Example, Point again.',
      'Bonus: try the 20-second tight version.',
    ],
    example: '"Yes, remote work should be the default. It saves commuting time and our team shipped faster last quarter. So yes — make it the default, with one team day."',
  },
  9: {
    confidence: 'Make people feel heard, so you stop worrying about what to say next.',
    steps: [
      'Read each response card.',
      'Tap "Listens" or "Does not listen".',
      'Read the reason — that is the listening trick.',
      'Then say your own echo out loud for 60 seconds.',
    ],
    example: '"So what I hear is: the deadline moved and you felt rushed. That sounds exhausting. What would help most right now?"',
  },
  10: {
    confidence: 'Drop the habits that make you sound unsure of yourself.',
    steps: [
      'Tap every filler/weak word in the sentence before the timer ends.',
      'Name one habit you want to stop.',
      'Say when it shows up and what it costs you.',
      'Say the replacement behaviour out loud — one clear action.',
    ],
    example: '"I over-explain when I am nervous. From now on I answer in two sentences, then pause and let them ask."',
  },
  11: {
    confidence: 'Sound calm and clear by replacing fillers with pauses.',
    steps: [
      'Read the clean lines on screen.',
      'Say each line out loud — no "um", no "like".',
      'When you feel a filler coming, pause instead.',
      'Finish with your cleanest, most confident line.',
    ],
    example: '"My main point is simple. (pause) Here is one example that proves it."',
  },
  12: {
    confidence: 'Control your pace so people can follow you and trust your words.',
    steps: [
      'Say the line slow, then steady, then energized.',
      'Notice which pace feels clear and natural.',
      'Deliver your message at a steady pace for 60 seconds.',
      'Pause before your key point and land the last word.',
    ],
    example: 'Slow for meaning... steady for clarity... then pause before the key word: "This — is what matters."',
  },
  13: {
    confidence: 'Hold attention with one clear story instead of rambling in circles.',
    steps: [
      'Tap the CAR cards into order: Conflict, Action, Result.',
      'Tell one real story on camera — not a made-up one.',
      'Use the five challenges to keep it tight (hook, stakes, action, result, change).',
      'Aim for the full 90 seconds with one arc and no side stories.',
    ],
    example: '"I froze during my first presentation. I rehearsed one slide at a time for a week. By Friday I presented without notes and got the project."',
  },
  14: {
    confidence: 'Be warm and memorable without forcing a joke or putting anyone down.',
    steps: [
      'Pick the punchline that lands warm, not mean.',
      'Deliver it in your own voice.',
      'Tell a short story that sets it up.',
      'Pause after the punchline — let the moment land.',
    ],
    example: '"I have the confidence of a browser with 47 tabs open — half of them are just searching how to be confident."',
  },
  15: {
    confidence: 'Stay calm and hold your boundary when someone pushes you.',
    steps: [
      'Follow the breathing circle: in for 4, out for 6.',
      'Tap the beat each time the breath changes.',
      'Say the tense line out loud, calmly.',
      'Use 4P (Pause, Process, Plan, Proceed) and the broken-record move.',
    ],
    example: '"I hear you. I still need us to keep this respectful. Let us take five minutes, then finish the handover."',
  },
  16: {
    confidence: 'Think on your feet without panicking or freezing.',
    steps: [
      'Spin for a surprise topic.',
      'Take a full three-second pause before you speak (silence is a power move).',
      'Use 3-2-1: three steps, two examples, one takeaway.',
      'If you stumble, restart with one clean sentence — no apology.',
    ],
    example: '"Three things: write it down, cut it in half, say it out loud. Two examples: a pitch and a toast. One takeaway: simple beats clever."',
  },
  17: {
    confidence: 'Pitch your idea clearly so people get it fast and trust you.',
    steps: [
      'Pick the strongest pitch opening.',
      'Say WHO you help and WHAT you do.',
      'Say WHY it matters.',
      'End with one clear ASK — confident finish.',
    ],
    example: '"I help students speak clearly, so they feel confident in interviews. I coach them with short daily practice. If you want to sound ready, try one session with me."',
  },
  18: {
    confidence: 'Bring everything together — calm, clear, structured, and confident.',
    steps: [
      'Order your boss-battle moves: opening, structure, close.',
      'Start with a calm first line (no "um").',
      'Give a structured middle with one real example.',
      'End with a strong close — this is your Future You moment.',
    ],
    example: '"I am someone who turns nervous energy into clear communication. Recently I used PREP to handle a tough question and landed my point. My takeaway: calm structure makes confidence visible."',
  },
};

const GAME_HOWTO: Record<string, string> = {
  swipe_quiz:
    'Fast game: each card shows a statement. Tap "Power move" if the statement follows the rule, "Trap" if it breaks it. You have 8 seconds per question. 3 hearts — a wrong answer or a timeout costs one. Your streak (Flame) adds points; the confidence meter tracks correct/total.',
  listening_quiz:
    'Fast game: each card plays a short clip. Tap "Power move" if the statement follows the rule, "Trap" if it breaks it. You have 8 seconds per question. 3 hearts — a wrong answer or a timeout costs one. Your streak (Flame) adds points; the confidence meter tracks correct/total.',
  drag_order:
    'Puzzle game: tap the cards in the correct order (use the hint to know what each card means). Check the order to score; accuracy = correct positions / total.',
  karaoke:
    'Performance game: say each line out loud, then tap "Nailed it - next line". Clear all lines to win.',
  breathing:
    'Sync game: follow the circle and tap when the breath changes (4 beats: in 4s, out 6s, in 4s, out 6s). Tap near each change; missed beats lower the score.',
  posture_hold:
    'Hold game: hold each posture cue for 8 seconds (one at a time).',
  filler_hunt:
    'Find game: tap every filler word (um, uh, like, you know…) before time runs out (20s). Wrong taps reduce the score.',
  say_three_ways:
    'Say game: say the fixed line in each of the 3 ways (one per emotion), then tap each when done.',
  pitch_builder:
    'Choice game: pick the strongest real-life line (1 best answer). A wrong pick shows the correct one.',
  curveball:
    'Roulette game: spin the wheel to get a surprise topic, then answer it out loud within 5 seconds.',
};

for (const level of PLAY_LEVELS) {
  level.guide = LEVEL_GUIDES[level.level];
  level.game.howToPlay = GAME_HOWTO[level.game.kind];
}

export const getLevelGuide = (level: PlayLevel): PlayGuide =>
  level.guide ?? {
    confidence: level.tagline,
    steps: [level.task.instruction],
    example: level.prompt,
  };

export const getLevelById = (id: string): PlayLevel | undefined =>
  PLAY_LEVELS.find((l) => l.id === id);

export const getLevelByNumber = (number: number): PlayLevel | undefined =>
  PLAY_LEVELS.find((l) => l.level === number);

export const computeStars = (score: number, level: PlayLevel): number => {
  if (score < level.unlockAfterScore) return 0;
  if (score >= level.unlockAfterScore + 15) return 3;
  if (score >= level.unlockAfterScore + 8) return 2;
  return 1;
};

const clampScore = (value: number) => Math.max(0, Math.min(100, Math.round(value)));

export const buildScoreBreakdown = (opts: {
  level: PlayLevel;
  warmup: number;
  seconds: number;
  covered: number;
}): ScoreBreakdown => {
  const warm = clampScore(opts.warmup);
  const hasSpeak = !!opts.level.game.needsMic && opts.level.game.speakSeconds > 0;

  if (!hasSpeak) {
    const total = warm;
    if (opts.level.game.kind === 'posture_hold') {
      const totalCues = opts.level.game.challenges?.length ?? 4;
      const held = Math.round((total / 100) * totalCues);
      return {
        total,
        parts: [
          { label: 'Posture checkpoints', points: total, max: 100, detail: `${held}/${totalCues} checkpoints held` },
        ],
      };
    }
    return {
      total,
      parts: [{ label: 'Accuracy', points: total, max: 100, detail: `${total}% correct` }],
    };
  }

  const target = Math.min(120, Math.max(8, opts.level.game.speakSeconds));
  const duration = Math.min(target, Math.max(0, opts.seconds));
  const durationFactor = target > 0 ? duration / target : 0;
  const totalChallenges = opts.level.game.challenges?.length ?? 0;

  const warmPts = Math.round((warm / 100) * 50);
  const speakPts = Math.round(durationFactor * 30);
  const coverPts = totalChallenges > 0 ? Math.round((Math.min(totalChallenges, opts.covered) / totalChallenges) * 20) : 0;
  const total = Math.min(100, warmPts + speakPts + coverPts);

  return {
    total,
    parts: [
      { label: 'Warm-up game', points: warmPts, max: 50, detail: `${warm}% correct` },
      {
        label: 'Speaking time',
        points: speakPts,
        max: 30,
        detail: `${Math.round(duration)}s of ${target}s${duration < target * 0.6 ? ' — speak longer' : ''}`,
      },
      {
        label: 'Challenges covered',
        points: coverPts,
        max: 20,
        detail: totalChallenges > 0 ? `${Math.min(totalChallenges, opts.covered)}/${totalChallenges} ticked` : 'No checklist',
      },
    ],
  };
};

export const summarizeBreakdown = (b: ScoreBreakdown): string =>
  b.parts.map((p) => `${p.label} ${p.points}/${p.max}`).join(' · ');

export const getTaskDurationSec = (level: PlayLevel): number => level.task?.durationSec ?? level.durationTargetSec;

export const getTaskGuidance = (task: PlayTask): string => {
  switch (task.type) {
    case 'articulation': return 'Say every word crisply — slow first, then build speed without slurring.';
    case 'clarity': return 'Make one clear point and support it with one concrete detail.';
    case 'conversation': return 'Open with a real hook — common ground, a specific compliment, or an opinion question.';
    case 'eye_contact': return 'Look directly into the camera and hold steady eye contact for the whole task.';
    case 'voice': return 'Vary your pitch, keep a steady pace, and pause before the important words.';
    case 'structure': return 'Use PREP: Point, Reason, Example, Point. Keep it tight.';
    case 'listening': return 'Echo their key phrase and show you understood how they felt.';
    case 'habits': return 'Name the habit you are dropping and the replacement you will use instead.';
    case 'storytelling': return 'Tell one arc: Conflict, Action, Result. No extra side stories.';
    case 'humor': return 'Land one light, relatable line — never punch down, and read the room.';
    case 'composure': return 'Stay calm, grounded and relaxed for the whole task.';
    case 'pressure': return 'Pause for 3 seconds, then make one solid point and build from it.';
    default: return task.instruction;
  }
};

export const getTaskTypeLabel = (taskType: PlayTaskType): string =>
  taskType.split('_').map((part) => part.charAt(0).toUpperCase() + part.slice(1)).join(' ');

export const getGameCameraLabel = (game: PlayGame): string => {
  switch (game.camera) {
    case 'live': return 'Live camera · not recorded';
    case 'record': return 'Camera recording';
    default: return game.needsMic ? 'Mic only · no camera' : 'No camera needed';
  }
};

export const getGameKindLabel = (kind: GameKind): string => {
  switch (kind) {
    case 'swipe_quiz': return 'Swipe quiz';
    case 'listening_quiz': return 'Listening quiz';
    case 'pitch_builder': return 'Pick & say';
    case 'posture_hold': return 'Live posture hold';
    case 'say_three_ways': return 'Voice play';
    case 'drag_order': return 'Tap-to-order puzzle';
    case 'filler_hunt': return 'Filler hunt';
    case 'breathing': return 'Breathing game';
    case 'curveball': return 'Curveball challenge';
    case 'karaoke':
    default: return 'Karaoke reading';
  }
};

export const formatTaskDuration = (seconds: number): string => {
  const mins = Math.floor(seconds / 60);
  const secs = seconds % 60;
  if (mins <= 0) return `${secs} sec`;
  if (secs === 0) return `${mins} min`;
  return `${mins} min ${secs} sec`;
};

export const getNextPlayableLevel = (
  progress: Record<string, LevelProgress>
): PlayLevel => {
  const available = PLAY_LEVELS.find((l) => getLevelStatus(l, progress).status === 'available');
  return available ?? PLAY_LEVELS[PLAY_LEVELS.length - 1];
};

export const getStreakMultiplier = (streakDays: number): number => {
  if (streakDays >= 7) return 1.2;
  if (streakDays >= 3) return 1.1;
  return 1;
};

export const getStreakMultiplierLabel = (streakDays: number): string => {
  if (streakDays >= 7) return '+20% XP bonus';
  if (streakDays >= 3) return '+10% XP bonus';
  return 'No streak bonus yet';
};

export const findBadge = (idOrTitle: string): GamificationBadge | undefined =>
  ALL_BADGES.find((b) => b.id === idOrTitle || b.title === idOrTitle);

export const hasBadge = (badges: string[], badge: GamificationBadge | string): boolean => {
  const key = typeof badge === 'string' ? badge : badge.id;
  const title = typeof badge === 'string' ? findBadge(badge)?.title : badge.title;
  return badges.includes(key) || (!!title && badges.includes(title));
};

export interface LevelProgress {
  bestScore: number;
  stars: number;
  attempts: number;
  status: 'locked' | 'available' | 'completed';
  completedAt: string | null;
}

export const getInitialLevelProgress = (): LevelProgress => ({
  bestScore: 0,
  stars: 0,
  attempts: 0,
  status: 'available',
  completedAt: null,
});

/**
 * Previous level in the displayed ladder. Unlock checks use ladder order, not
 * the numeric suffix in an id, because stable ids are not guaranteed to match
 * the level number (legacy activities keep their original ids).
 */
export const getPreviousLevel = (level: PlayLevel): PlayLevel | undefined => {
  const index = PLAY_LEVELS.findIndex((candidate) => candidate.id === level.id);
  return index > 0 ? PLAY_LEVELS[index - 1] : undefined;
};

export const getLevelStatus = (
  level: PlayLevel,
  progress: Record<string, LevelProgress>
): LevelProgress => {
  const stored = progress[level.id];
  // A level that was already cleared stays cleared even if new levels were
  // inserted earlier in the ladder (keeps migrated progress honest).
  if (stored?.status === 'completed') return stored;

  const prev = getPreviousLevel(level);
  if (prev && progress[prev.id]?.status !== 'completed') {
    return { bestScore: 0, stars: 0, attempts: 0, status: 'locked', completedAt: null };
  }
  return stored ?? { ...getInitialLevelProgress(), status: 'available' };
};

export const isLevelUnlocked = (
  levelNumber: number,
  progress: Record<string, LevelProgress>
): boolean => {
  const level = getLevelByNumber(levelNumber);
  if (!level) return false;
  const prev = getPreviousLevel(level);
  if (!prev) return true;
  return progress[prev.id]?.status === 'completed';
};

export interface PlayerRank {
  level: number;
  title: string;
  emoji: string;
  minXp: number;
  maxXp: number;
  perk: string;
  description: string;
  color: string;
}

export const PLAYER_RANKS: PlayerRank[] = [
  { level: 1, title: 'Novice Speaker', emoji: '🌱', minXp: 0, maxXp: 100, perk: 'Unlocks Core Video Analysis', description: 'Starting the journey to overcome camera shyness and find your natural speaking voice.', color: 'from-emerald-400 to-green-600' },
  { level: 2, title: 'Vocal Explorer', emoji: '🗣️', minXp: 100, maxXp: 250, perk: 'Unlocks Tone & Emotional Presence Breakdown', description: 'Developing comfort speaking on camera and observing your voice tonality.', color: 'from-teal-400 to-emerald-600' },
  { level: 3, title: 'Articulate Apprentice', emoji: '🎤', minXp: 250, maxXp: 450, perk: 'Unlocks Filler Word Heatmap', description: 'Consciously trimming filler words and structuring thoughts before speaking.', color: 'from-cyan-400 to-blue-600' },
  { level: 4, title: 'Poised Communicator', emoji: '🎙️', minXp: 450, maxXp: 700, perk: 'Unlocks Posture & Eye Contact Tracking', description: 'Mastering posture, steady eye contact, and comfortable pauses.', color: 'from-blue-400 to-indigo-600' },
  { level: 5, title: 'Confident Storyteller', emoji: '📖', minXp: 700, maxXp: 1000, perk: 'Unlocks STAR Method Narrative Guide', description: 'Structuring clear narratives that hook listeners and deliver memorable takeaways.', color: 'from-indigo-400 to-purple-600' },
  { level: 6, title: 'Dynamic Presenter', emoji: '✨', minXp: 1000, maxXp: 1400, perk: 'Unlocks Pacing & Pitch Modulation Curves', description: 'Modulating energy and pitch dynamically to keep audiences engaged.', color: 'from-purple-400 to-pink-600' },
  { level: 7, title: 'Persuasive Speaker', emoji: '⚡', minXp: 1400, maxXp: 1900, perk: 'Unlocks Audience Persuasion Index', description: 'Delivering persuasive arguments that move listeners to action.', color: 'from-amber-400 to-orange-600' },
  { level: 8, title: 'Stage Commander', emoji: '🎯', minXp: 1900, maxXp: 2500, perk: 'Unlocks Impromptu Pressure Drills', description: 'Effortlessly speaking off-the-cuff with zero preparation under pressure.', color: 'from-orange-400 to-red-600' },
  { level: 9, title: 'Charismatic Orator', emoji: '🔥', minXp: 2500, maxXp: 3300, perk: 'Unlocks Executive Presence Benchmark', description: 'Radiating executive presence, genuine warmth, and quiet authority.', color: 'from-rose-500 to-red-700' },
  { level: 10, title: 'The Future You', emoji: '👑', minXp: 3300, maxXp: 5000, perk: 'Grandmaster Orator — All Insights & Badges Unlocked', description: 'You speak with unshakeable confidence, clarity, and authenticity.', color: 'from-amber-300 via-yellow-500 to-amber-600' },
];

export interface PlayerLevelInfo {
  currentRank: PlayerRank;
  nextRank: PlayerRank | null;
  level: number;
  totalXp: number;
  xpInCurrentLevel: number;
  xpNeededForNextLevel: number;
  progressPercent: number;
}

export const calculatePlayerLevel = (xp: number): PlayerLevelInfo => {
  const clampedXp = Math.max(0, xp);
  let currentRank = PLAYER_RANKS[0];
  for (const rank of PLAYER_RANKS) {
    if (clampedXp >= rank.minXp) currentRank = rank;
  }
  const currentIndex = PLAYER_RANKS.findIndex((r) => r.level === currentRank.level);
  const nextRank = currentIndex < PLAYER_RANKS.length - 1 ? PLAYER_RANKS[currentIndex + 1] : null;
  if (!nextRank) {
    return { currentRank, nextRank: null, level: currentRank.level, totalXp: clampedXp, xpInCurrentLevel: clampedXp - currentRank.minXp, xpNeededForNextLevel: 0, progressPercent: 100 };
  }
  const xpSpan = nextRank.minXp - currentRank.minXp;
  const xpProgress = clampedXp - currentRank.minXp;
  const progressPercent = Math.min(100, Math.max(0, Math.round((xpProgress / xpSpan) * 100)));
  return { currentRank, nextRank, level: currentRank.level, totalXp: clampedXp, xpInCurrentLevel: xpProgress, xpNeededForNextLevel: Math.max(0, nextRank.minXp - clampedXp), progressPercent };
};

export interface GamificationBadge {
  id: string;
  title: string;
  emoji: string;
  category: 'Level' | 'Streak' | 'Skill' | 'Milestone' | 'Task';
  rarity: 'Common' | 'Rare' | 'Epic' | 'Legendary';
  description: string;
  criteria: string;
}

export const TASK_BADGE_IDS: Record<PlayTaskType, string> = {
  articulation: 'badge-task-articulation',
  clarity: 'badge-task-clarity',
  conversation: 'badge-task-conversation',
  eye_contact: 'badge-task-eye-contact',
  voice: 'badge-task-voice',
  structure: 'badge-task-structure',
  listening: 'badge-task-listening',
  habits: 'badge-task-habits',
  storytelling: 'badge-task-storytelling',
  humor: 'badge-task-humor',
  composure: 'badge-task-composure',
  pressure: 'badge-task-pressure',
};

export const ALL_BADGES: GamificationBadge[] = [
  { id: 'badge-calm-starter', title: 'Calm Starter', emoji: '🌿', category: 'Level', rarity: 'Common', description: 'Mastered the calm reset on Level 1.', criteria: 'Clear Level 1 with 45+ score' },
  { id: 'badge-confidence-spark', title: 'Confidence Spark', emoji: '💪', category: 'Level', rarity: 'Common', description: 'Built your confidence mindset on Level 2.', criteria: 'Clear Level 2 with 50+ score' },
  { id: 'badge-twister-tongue', title: 'Twister Tongue', emoji: '👅', category: 'Level', rarity: 'Common', description: 'Warmed up your articulation on Level 3.', criteria: 'Clear Level 3 with 52+ score' },
  { id: 'badge-seven-c', title: 'Seven-C Master', emoji: '✅', category: 'Level', rarity: 'Common', description: 'Hit the 7 Cs of communication on Level 4.', criteria: 'Clear Level 4 with 54+ score' },
  { id: 'badge-conversation-opener', title: 'Conversation Opener', emoji: '🤝', category: 'Level', rarity: 'Rare', description: 'Opened a real conversation on Level 5.', criteria: 'Clear Level 5 with 55+ score' },
  { id: 'badge-presence-pro', title: 'Presence Pro', emoji: '🧍', category: 'Level', rarity: 'Rare', description: 'Held calm eye contact and strong body language on Level 6.', criteria: 'Clear Level 6 with 58+ score' },
  { id: 'badge-voice-artist', title: 'Voice Artist', emoji: '🎙️', category: 'Level', rarity: 'Rare', description: 'Played with pitch, pace and pause on Level 7.', criteria: 'Clear Level 7 with 61+ score' },
  { id: 'badge-prep-master', title: 'PREP Master', emoji: '🧩', category: 'Level', rarity: 'Epic', description: 'Structured a tight PREP answer on Level 8.', criteria: 'Clear Level 8 with 64+ score' },
  { id: 'badge-active-listener', title: 'Active Listener', emoji: '👂', category: 'Level', rarity: 'Epic', description: 'Listened, echoed and empathized on Level 9.', criteria: 'Clear Level 9 with 67+ score' },
  { id: 'badge-habit-breaker', title: 'Habit Breaker', emoji: '🛑', category: 'Level', rarity: 'Epic', description: 'Dropped a habit and replaced it with a power move on Level 10.', criteria: 'Clear Level 10 with 70+ score' },
  { id: 'badge-clean-speaker', title: 'Clean Speaker', emoji: '🧹', category: 'Level', rarity: 'Epic', description: 'Replaced fillers with power pauses on Level 11.', criteria: 'Clear Level 11 with 72+ score' },
  { id: 'badge-pace-master', title: 'Pace Master', emoji: '⏱️', category: 'Level', rarity: 'Epic', description: 'Found a steady, confident pace on Level 12.', criteria: 'Clear Level 12 with 73+ score' },
  { id: 'badge-car-storyteller', title: 'CAR Storyteller', emoji: '🎬', category: 'Level', rarity: 'Epic', description: 'Told a clear Conflict-Action-Result story on Level 13.', criteria: 'Clear Level 13 with 75+ score' },
  { id: 'badge-warm-wit', title: 'Warm Wit', emoji: '😄', category: 'Level', rarity: 'Epic', description: 'Landed a light, relatable funny line on Level 14.', criteria: 'Clear Level 14 with 76+ score' },
  { id: 'badge-conflict-cool', title: 'Conflict Cool', emoji: '🧊', category: 'Level', rarity: 'Legendary', description: 'Stayed calm and held a boundary in conflict on Level 15.', criteria: 'Clear Level 15 with 80+ score' },
  { id: 'badge-pressure-thinker', title: 'Pressure Thinker', emoji: '⚡', category: 'Level', rarity: 'Legendary', description: 'Thought fast and stayed clear under pressure on Level 16.', criteria: 'Clear Level 16 with 82+ score' },
  { id: 'badge-pitch-pro', title: 'Pitch Pro', emoji: '🚀', category: 'Level', rarity: 'Legendary', description: 'Delivered a sharp elevator pitch on Level 17.', criteria: 'Clear Level 17 with 84+ score' },
  { id: 'badge-future-you', title: 'Future You', emoji: '👑', category: 'Level', rarity: 'Legendary', description: 'Brought it all together and won the final boss on Level 18.', criteria: 'Clear Level 18 with 86+ score' },

  { id: 'badge-task-articulation', title: 'Crisp Speaker', emoji: '👅', category: 'Task', rarity: 'Common', description: 'Completed an articulation warm-up bot task.', criteria: 'Complete an articulation bot task' },
  { id: 'badge-task-clarity', title: 'Clear & Concise', emoji: '✅', category: 'Task', rarity: 'Common', description: 'Completed a clarity-focused bot task.', criteria: 'Complete a clarity bot task' },
  { id: 'badge-task-conversation', title: 'Ice Breaker', emoji: '🤝', category: 'Task', rarity: 'Rare', description: 'Completed a conversation-starter bot task.', criteria: 'Complete a conversation bot task' },
  { id: 'badge-task-eye-contact', title: 'Lock In', emoji: '🧍', category: 'Task', rarity: 'Rare', description: 'Held steady presence through an eye-contact/body-language task.', criteria: 'Complete an eye contact bot task' },
  { id: 'badge-task-voice', title: 'Voice Player', emoji: '🎙️', category: 'Task', rarity: 'Rare', description: 'Completed a voice bot task.', criteria: 'Complete a voice bot task' },
  { id: 'badge-task-structure', title: 'Structured Mind', emoji: '🧩', category: 'Task', rarity: 'Rare', description: 'Completed a structure-focused bot task.', criteria: 'Complete a structure bot task' },
  { id: 'badge-task-listening', title: 'Deep Listener', emoji: '👂', category: 'Task', rarity: 'Epic', description: 'Completed a listening bot task.', criteria: 'Complete a listening bot task' },
  { id: 'badge-task-habits', title: 'Habit Keeper', emoji: '🧹', category: 'Task', rarity: 'Epic', description: 'Completed a habit-breaking bot task.', criteria: 'Complete a habits bot task' },
  { id: 'badge-task-storytelling', title: 'Storyteller', emoji: '🎬', category: 'Task', rarity: 'Epic', description: 'Completed a storytelling bot task.', criteria: 'Complete a storytelling bot task' },
  { id: 'badge-task-humor', title: 'Comic Timing', emoji: '😄', category: 'Task', rarity: 'Epic', description: 'Completed a humor bot task.', criteria: 'Complete a humor bot task' },
  { id: 'badge-task-composure', title: 'Composure Elite', emoji: '🧊', category: 'Task', rarity: 'Epic', description: 'Completed a composure-focused bot task.', criteria: 'Complete a composure bot task' },
  { id: 'badge-task-pressure', title: 'Pressure Player', emoji: '⚡', category: 'Task', rarity: 'Legendary', description: 'Completed a pressure bot task and kept one solid point.', criteria: 'Complete a pressure bot task' },

  { id: 'badge-streak-3', title: '3-Day Fire', emoji: '🔥', category: 'Streak', rarity: 'Common', description: 'Maintained a 3-day reflection speaking streak.', criteria: 'Record 3 days in a row' },
  { id: 'badge-streak-7', title: 'Weekly Warrior', emoji: '⚡', category: 'Streak', rarity: 'Rare', description: 'Kept the momentum alive for a full week.', criteria: 'Record 7 days in a row' },
  { id: 'badge-zero-fillers', title: 'Zero Filler Ninja', emoji: '🥷', category: 'Skill', rarity: 'Epic', description: 'Delivered a session with virtually zero filler words.', criteria: 'Achieve 95+ score on speech clarity' },
  { id: 'badge-streak-30', title: 'Unstoppable', emoji: '💪', category: 'Streak', rarity: 'Legendary', description: 'A full month of showing up for yourself.', criteria: 'Record 30 days in a row' },
  { id: 'badge-quest-complete', title: 'The Future You', emoji: '👑', category: 'Milestone', rarity: 'Legendary', description: 'Cleared every level of the 18-level quest and became the speaker you imagined.', criteria: 'Clear all 18 practice levels' },
];
