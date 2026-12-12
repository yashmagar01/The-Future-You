import { useEffect, useMemo, useRef, useState } from "react"; // useState = memory, useMemo = remember value, useRef = mutable box, useEffect = cleanup
import { Link } from "react-router-dom"; // Link for going back to the Learn page
import { motion, AnimatePresence } from "framer-motion"; // motion = animated tags, AnimatePresence = animate things leaving the screen
import type { FlashLesson, Card } from "../../data/learnTypes"; // import our lesson type and card type

function Confetti() { // confetti burst for the recap card
  const pieces = useMemo(() => Array.from({ length: 28 }, (_, i) => ({ // make 28 pieces once (like a list of 28 items)
    id: i, // unique id for each piece
    left: Math.random() * 100, // random horizontal start, in percent
    delay: Math.random() * 0.4, // random delay so they don't all fall together
    size: 6 + Math.random() * 8, // random size in pixels
    color: ["#facc15", "#34d399", "#60a5fa", "#ffffff", "#f472b6"][i % 5], // pick a colour in turn
    spin: Math.random() * 720 - 360, // random spin amount in degrees
  })), []); // empty list = calculate only once
  return ( // what shows on screen
    <div className="pointer-events-none absolute inset-0 overflow-hidden"> {/* layer over the card, ignores clicks */}
      {pieces.map((p) => ( // loop over every piece
        <motion.span // one animated piece
          key={p.id} // key helps React tell pieces apart
          className="absolute top-0 block rounded-sm" // start at the top edge
          style={{ left: `${p.left}%`, width: p.size, height: p.size, background: p.color }} // position, size and colour
          initial={{ y: -20, opacity: 1, rotate: 0 }} // start above the card
          animate={{ y: 380, opacity: 0, rotate: p.spin }} // fall down, fade out, spin
          transition={{ duration: 1.8, delay: p.delay, ease: "easeIn" }} // how long and how it speeds up
        />
      ))}
    </div>
  );
} // end of Confetti

function FlipCard({ question, answer }: { question: string; answer: string }) { // 3D flip card
  const [flipped, setFlipped] = useState(false); // remembers if the card is flipped
  return ( // what shows on screen
    <div> {/* outer box */}
      <div style={{ perspective: 1000 }}> {/* perspective gives the 3D depth */}
        <motion.div // the part that rotates
          className="relative min-h-[130px]" // keeps space for the text
          style={{ transformStyle: "preserve-3d" }} // keep both faces in 3D space
          animate={{ rotateY: flipped ? 180 : 0 }} // rotate half a turn when flipped
          transition={{ duration: 0.6 }} // takes 0.6 seconds
        >
          <div className="absolute inset-0" style={{ backfaceVisibility: "hidden" }}>{question}</div> {/* front face: question, hidden when turned away */}
          <div className="absolute inset-0" style={{ backfaceVisibility: "hidden", transform: "rotateY(180deg)" }}>{answer}</div> {/* back face: answer, pre-turned around */}
        </motion.div>
      </div>
      <button onClick={() => setFlipped(!flipped)}>{flipped ? "Show question" : "Flip to see answer"}</button> {/* toggles the flip */}
    </div>
  );
} // end of FlipCard

function QuizCard({ question, options, answerIndex }: { question: string; options: string[]; answerIndex: number }) { // quiz card
  const [picked, setPicked] = useState<number | null>(null); // which option was tapped, null = none yet
  return ( // what shows on screen
    <div> {/* outer box */}
      <p>{question}</p> {/* the quiz question */}
      {options.map((option, i) => { // loop over every option
        const isRight = i === answerIndex; // true if this option is the right answer
        const isPicked = picked === i; // true if the user tapped this option
        const btnClass = // choose button colour after the user taps
          picked === null // has the user tapped yet?
            ? "" // not yet: keep the default white look
            : isRight // this is the right option
              ? "!bg-green-500 !text-white !opacity-100" // turn green with white text
              : isPicked // user tapped this wrong option
                ? "!bg-red-500 !text-white !opacity-100" // turn red with white text
                : "!opacity-60"; // all other options fade out
        return ( // render the animated option row
          <motion.div // animated wrapper around each option
            key={i} // key helps React tell rows apart
            animate={ // choose the animation for this row
              picked === i // is this the option the user tapped?
                ? i === answerIndex // yes: was it the right one?
                  ? { scale: [1, 1.08, 1] } // right answer: small pop
                  : { x: [0, -10, 10, -10, 10, 0] } // wrong answer: shake left and right
                : {} // not tapped: no animation
            }
            transition={{ duration: 0.4 }} // animation length
          >
            <button className={btnClass} onClick={() => setPicked(i)} disabled={picked !== null}>{option}</button> {/* tap to answer, locked after first tap */}
          </motion.div>
        );
      })}
      {picked !== null && ( // show the result only after a tap
        <motion.p // result text fades in
          className="mt-3 font-bold" // bold with space above
          initial={{ opacity: 0, y: 8 }} // start slightly lower and invisible
          animate={{ opacity: 1, y: 0 }} // move up and appear
        >
          {picked === answerIndex ? "✅ Correct!" : "❌ Not quite. Right answer: " + options[answerIndex]} {/* compare tapped index with the right one */}
        </motion.p>
      )}
    </div>
  );
} // end of QuizCard

function SayThisCard({ mode = "say", dont, say }: { mode?: "say" | "do"; dont: string; say: string }) { // shows Don't say/do above Say/Do this
  const isDo = mode === "do"; // check if this card is about physical actions
  return ( // stack the red and green boxes
    <div className="space-y-3"> {/* vertical gap between the two boxes */}
      <div className="rounded-2xl bg-red-600/90 p-4 text-white shadow"> {/* big red box on top */}
        <p className="text-xs font-bold uppercase tracking-wide opacity-90">{isDo ? "❌ Don't do" : "❌ Don't say"}</p> {/* red box label */}
        <p className="mt-1 text-base font-medium">{dont}</p> {/* what to avoid */}
      </div>
      <div className="rounded-2xl bg-green-600/90 p-4 text-white shadow"> {/* big green box below */}
        <p className="text-xs font-bold uppercase tracking-wide opacity-90">{isDo ? "✅ Do this" : "✅ Say this"}</p> {/* green box label */}
        <p className="mt-1 text-base font-medium">{say}</p> {/* what to do or say */}
      </div>
    </div>
  );
} // end of SayThisCard

type VoiceExample = Extract<Card, { kind: "voicedemo" }>["examples"][number]; // type for one voice demo example
type FillerKind = "hmm" | "uh" | "um"; // the three filler sounds we can synthesise
type DemoStep = { kind: "say"; text: string } | { kind: "pause" } | { kind: "filler"; filler: FillerKind }; // one step in a voice demo

function parseDemoSteps(text: string): DemoStep[] { // split demo text into speech, pause, and filler steps
  const tokens = text.split(/(\s*\|\s*|\{hmm\}|\{uh\}|\{um\})/g); // break text on pauses and filler tokens
  const steps: DemoStep[] = []; // list of steps in speaking order
  for (const token of tokens) { // check each piece one by one
    if (!token) continue; // skip empty strings from split
    if (/^\s*\|\s*$/.test(token)) steps.push({ kind: "pause" }); // pipe means a 600 ms pause
    else if (token === "{hmm}") steps.push({ kind: "filler", filler: "hmm" }); // hmm filler token
    else if (token === "{uh}") steps.push({ kind: "filler", filler: "uh" }); // uh filler token
    else if (token === "{um}") steps.push({ kind: "filler", filler: "um" }); // um filler token
    else if (token.trim()) steps.push({ kind: "say", text: token.trim() }); // normal words to speak
  }
  return steps; // return all steps in order
} // end of parseDemoSteps

function playTone( // synthesises one hum ("hmm") or schwa ("uh") sound with Web Audio
  kind: "hmm" | "uh", // which sound to make
  ctx: AudioContext, // active Web Audio context
  speed: number, // example rate so fast demos get shorter fillers
  oscs: OscillatorNode[], // list to track oscillators for cleanup
  timers: number[], // list to track timers for cleanup
): Promise<void> { // resolves when the sound finishes
  return new Promise((resolve) => { // wrap audio timing in a Promise
    if (ctx.state === "closed") { resolve(); return; } // stop if context was closed
    const rate = Math.max(0.5, speed || 1); // guard against zero or tiny rate
    const dur = (kind === "hmm" ? 0.7 : 0.4) / rate; // hmm ~0.7 s, uh ~0.4 s
    const now = ctx.currentTime; // current audio clock time
    const osc = ctx.createOscillator(); // main voice-like sawtooth wave
    osc.type = "sawtooth"; // rich harmonics like vocal cords
    const env = ctx.createGain(); // volume envelope node
    env.gain.setValueAtTime(0.0001, now); // start silent
    env.gain.linearRampToValueAtTime(0.6, now + Math.min(0.05, dur * 0.2)); // fast fade-in to louder 0.6 fallback gain
    env.gain.exponentialRampToValueAtTime(0.0001, now + dur); // slow fade-out to silence
    env.connect(ctx.destination); // send sound to speakers
    oscs.push(osc); // remember oscillator so stopSpeech can halt it
    if (kind === "hmm") { // closed-mouth hum: 170 Hz down to 140 Hz with light vibrato
      osc.frequency.setValueAtTime(170, now); // higher start pitch for fallback hum
      osc.frequency.linearRampToValueAtTime(140, now + dur); // gentle downward glide
      const lfo = ctx.createOscillator(); // slow wave for light vibrato
      const lfoGain = ctx.createGain(); // how strong the vibrato is
      lfo.frequency.setValueAtTime(5.5, now); // natural vibrato speed
      lfoGain.gain.setValueAtTime(3, now); // subtle 3 Hz wobble
      lfo.connect(lfoGain); // wire LFO into its depth control
      lfoGain.connect(osc.frequency); // modulate main pitch
      lfo.start(now); // start vibrato
      lfo.stop(now + dur); // stop vibrato with main sound
      oscs.push(lfo); // track LFO for cleanup
      const lp = ctx.createBiquadFilter(); // lowpass removes harsh buzz
      lp.type = "lowpass"; // lowpass filter mode
      lp.frequency.setValueAtTime(900, now); // cutoff near 900 Hz
      const bp = ctx.createBiquadFilter(); // bandpass shapes the closed-mouth hum
      bp.type = "bandpass"; // bandpass filter mode
      bp.frequency.setValueAtTime(280, now); // center near 280 Hz
      bp.Q.setValueAtTime(2, now); // gentle resonance
      osc.connect(lp); // sawtooth into lowpass
      lp.connect(bp); // lowpass into bandpass
      bp.connect(env); // bandpass into volume envelope
    } else { // open "uh" (schwa): 190 Hz through two bandpass filters (500 Hz and 1500 Hz)
      osc.frequency.setValueAtTime(190, now); // higher fallback pitch near 190 Hz
      const bp1 = ctx.createBiquadFilter(); // first vowel formant
      bp1.type = "bandpass"; // bandpass filter mode
      bp1.frequency.setValueAtTime(500, now); // center near 500 Hz
      bp1.Q.setValueAtTime(4, now); // vowel-like width
      const bp2 = ctx.createBiquadFilter(); // second vowel formant
      bp2.type = "bandpass"; // bandpass filter mode
      bp2.frequency.setValueAtTime(1500, now); // center near 1500 Hz
      bp2.Q.setValueAtTime(5, now); // vowel-like width
      osc.connect(bp1); // send to first formant
      osc.connect(bp2); // send to second formant in parallel
      bp1.connect(env); // mix first formant into envelope
      bp2.connect(env); // mix second formant into envelope
    }
    osc.start(now); // start playing the sound
    osc.stop(now + dur); // schedule clean stop
    const id = window.setTimeout(resolve, dur * 1000); // resolve when sound finishes
    timers.push(id); // track timer so stopSpeech can cancel it
  });
} // end of playTone

async function playFiller( // plays "hmm", "uh", or "um" (uh + hmm) and resolves when done
  kind: FillerKind, // which filler token to play
  ctx: AudioContext, // active Web Audio context
  speed: number, // example rate
  oscs: OscillatorNode[], // oscillator list for cleanup
  timers: number[], // timer list for cleanup
): Promise<void> { // resolves when the filler ends
  if (kind === "um") { // "um" is "uh" followed straight away by "hmm"
    await playTone("uh", ctx, speed, oscs, timers); // play the open "uh" first
    await playTone("hmm", ctx, speed, oscs, timers); // then close into "hmm"
    return; // finished both parts
  }
  await playTone(kind, ctx, speed, oscs, timers); // play single "hmm" or "uh"
} // end of playFiller

const DEMO_RECORDINGS = new Set(["thinking-fast-under-pressure", "clean-speech", "voice-3p", "pitch-command"]); // lessons with full wrong-way recordings
const FEMALE_VOICES = ["Jenny", "Aria", "Zira", "Samantha", "Female"]; // preferred female English voice names

function pickFemaleVoice(voices: SpeechSynthesisVoice[]): SpeechSynthesisVoice | null { // picks a female English voice or null
  const en = voices.filter((v) => v.lang.toLowerCase().startsWith("en")); // keep only English voices
  for (const name of FEMALE_VOICES) { // check preferred names in priority order
    const match = en.find((v) => v.name.toLowerCase().includes(name.toLowerCase())); // find first matching voice
    if (match) return match; // return the first female match found
  }
  return null; // fall back to default voice if none matched
} // end of pickFemaleVoice

function VoiceDemoCard({ title, examples, lessonId }: { title: string; examples: VoiceExample[]; lessonId: string }) { // interactive voice demo card
  const [active, setActive] = useState<"wrong" | "right" | null>(null); // which avatar is speaking right now
  const [done, setDone] = useState<Record<string, boolean>>({}); // remembers which examples finished speaking
  const timersRef = useRef<number[]>([]); // holds active pause and audio timers
  const oscsRef = useRef<OscillatorNode[]>([]); // holds active Web Audio oscillators
  const ctxRef = useRef<AudioContext | null>(null); // holds the current AudioContext
  const audioRef = useRef<HTMLAudioElement | null>(null); // holds the current Audio element
  const voiceRef = useRef<SpeechSynthesisVoice | null>(null); // holds the chosen female English voice
  const runIdRef = useRef(0); // tracks the current speech run so old callbacks stop
  const supported = typeof window !== "undefined" && "speechSynthesis" in window; // check if browser can speak

  const stopSpeech = () => { // stops any active speech, Audio, timers, oscillators, and AudioContext
    runIdRef.current += 1; // invalidate any older speech callbacks
    if (audioRef.current) { // stop any playing filler recording
      audioRef.current.pause(); // pause the audio element
      audioRef.current.currentTime = 0; // rewind to start
      audioRef.current = null; // clear the audio reference
    }
    for (const id of timersRef.current) window.clearTimeout(id); // clear every waiting timer
    timersRef.current = []; // reset timer list
    for (const osc of oscsRef.current) { // stop every running oscillator
      try { osc.stop(); } catch { /* ignore if already stopped */ } // safe stop
    }
    oscsRef.current = []; // reset oscillator list
    if (ctxRef.current) { // close AudioContext if open
      try { void ctxRef.current.close(); } catch { /* ignore close errors */ } // release audio hardware
      ctxRef.current = null; // clear context reference
    }
    if (supported) { // only call speechSynthesis if the browser supports it
      window.speechSynthesis.cancel(); // stop any queued or playing speech
    }
    setActive(null); // clear the active avatar state
  }; // end of stopSpeech

  useEffect(() => () => stopSpeech(), []); // stop everything when leaving this card

  useEffect(() => { // load and watch available browser voices
    if (!supported) return; // skip if speechSynthesis is missing
    const updateVoice = () => { voiceRef.current = pickFemaleVoice(window.speechSynthesis.getVoices()); }; // pick female voice
    updateVoice(); // try right away in case voices are already loaded
    window.speechSynthesis.addEventListener("voiceschanged", updateVoice); // wait for late-loading voices
    return () => window.speechSynthesis.removeEventListener("voiceschanged", updateVoice); // clean up listener on unmount
  }, [supported]); // run once when mounted

  const handleTap = (ex: VoiceExample) => { // runs when the user taps an avatar
    if (active === ex.label) { // did the user tap the already-speaking avatar?
      stopSpeech(); // yes: stop the speech
      return; // exit early
    }
    stopSpeech(); // stop any other speech first
    const myRun = ++runIdRef.current; // create a new id for this speech run
    setActive(ex.label); // mark this avatar as active
    const AudioCtx = typeof window !== "undefined" // look up AudioContext inside tap handler
      ? (window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext) // standard or webkit fallback
      : undefined; // no window in SSR
    if (AudioCtx) { // create AudioContext if browser supports Web Audio
      try {
        ctxRef.current = new AudioCtx(); // create fresh context on user tap
        if (ctxRef.current.state === "suspended") void ctxRef.current.resume(); // wake context if needed
      } catch {
        ctxRef.current = null; // skip audio if creation fails
      }
    }
    const steps = parseDemoSteps(ex.text); // split text into speech, pause, and filler steps
    const finish = () => { // clean up state once all steps finish
      if (runIdRef.current !== myRun) return; // stop if cancelled
      setActive(null); // stop bouncing
      setDone((prev) => ({ ...prev, [ex.label]: true })); // show the tip line
    }; // end of finish
    const runStep = (i: number) => { // runs one step at a time in order
      if (runIdRef.current !== myRun) return; // stop if this run was cancelled
      if (i >= steps.length) { finish(); return; } // all steps finished
      const step = steps[i]; // current step to play
      if (step.kind === "pause") { // 600 ms pause between phrases
        const id = window.setTimeout(() => runStep(i + 1), 600); // wait 600 ms then continue
        timersRef.current.push(id); // track timer for cleanup
        return; // wait for timer
      }
      if (step.kind === "filler") { // play recorded filler, or fall back to synthesis
        const playRecording = () => new Promise<void>((resolve) => { // wrap Audio playback in a Promise
          const audio = new Audio(`/audio/fillers/${step.filler}.mp3`); // load the recorded mp3 filler clip
          audio.volume = 1.0; // keep filler at full volume
          audioRef.current = audio; // remember so stopSpeech can stop it
          const fallback = () => { // use synthesised sound if the file fails to load
            if (runIdRef.current !== myRun) { resolve(); return; } // skip if cancelled
            if (!ctxRef.current) { resolve(); return; } // skip if Web Audio is unavailable
            void playFiller(step.filler, ctxRef.current, ex.rate, oscsRef.current, timersRef.current).then(resolve); // play fallback tone
          }; // end of fallback
          audio.addEventListener("ended", () => { // resolve when recording finishes
            if (audioRef.current === audio) audioRef.current = null; // clear reference
            resolve(); // move on to next step
          }, { once: true }); // run listener only once
          audio.addEventListener("error", () => { // fall back on load or decode error
            if (audioRef.current === audio) audioRef.current = null; // clear reference
            fallback(); // play synthesised fallback
          }, { once: true }); // run listener only once
          void audio.play().catch(() => { // handle autoplay or play rejection
            if (audioRef.current === audio) audioRef.current = null; // clear reference
            fallback(); // play synthesised fallback
          }); // start playing recording
        }); // end of playRecording
        void playRecording().then(() => runStep(i + 1)); // play filler then continue
        return; // wait for filler Promise
      }
      if (!supported) { runStep(i + 1); return; } // skip speech if speechSynthesis is missing
      const utter = new SpeechSynthesisUtterance(step.text); // create browser speech object
      if (voiceRef.current) utter.voice = voiceRef.current; // use female English voice if found
      utter.rate = ex.rate; // set speaking speed
      utter.pitch = ex.pitch; // set voice pitch
      utter.volume = 0.8; // keep speech slightly softer so fillers stand out
      utter.onend = () => runStep(i + 1); // move to next step when finished
      utter.onerror = () => runStep(i + 1); // continue even if speech errors
      window.speechSynthesis.speak(utter); // start speaking this part
    }; // end of runStep
    if (ex.label === "wrong" && DEMO_RECORDINGS.has(lessonId)) { // play full recording for supported wrong demos
      const demoAudio = new Audio(`/audio/demos/${lessonId}.mp3`); // load the full wrong-way recording
      demoAudio.volume = 1.0; // play recording at full volume
      audioRef.current = demoAudio; // remember so stopSpeech can pause and rewind it
      const fallbackToSteps = () => { // fall back to token speech if the file fails
        if (audioRef.current === demoAudio) audioRef.current = null; // clear reference
        if (runIdRef.current !== myRun) return; // stop if cancelled
        if (!supported && !ctxRef.current) { finish(); return; } // show bubble and tip if no audio works
        runStep(0); // run the normal token steps
      }; // end of fallbackToSteps
      demoAudio.addEventListener("ended", () => { // finish when recording ends
        if (audioRef.current === demoAudio) audioRef.current = null; // clear reference
        finish(); // stop bouncing and show tip
      }, { once: true }); // run listener only once
      demoAudio.addEventListener("error", fallbackToSteps, { once: true }); // fall back on load error
      void demoAudio.play().catch(fallbackToSteps); // start playing or fall back
      return; // wait for demo recording
    }
    if (!supported && !ctxRef.current) { // neither speech nor Web Audio available
      setDone((prev) => ({ ...prev, [ex.label]: true })); // still show bubble and tip
      return; // exit early
    }
    runStep(0); // start with the first step
  }; // end of handleTap

  return ( // render the title and avatar buttons
    <div className="space-y-3"> {/* stack title and examples */}
      <p className="text-base font-semibold">{title}</p> {/* demo title */}
      {!supported && <p className="text-xs opacity-85">Audio not supported on this browser</p>} {/* fallback note */}
      <div className="grid grid-cols-2 gap-3"> {/* two avatars side by side */}
        {examples.map((ex) => { // loop over wrong and right examples
          const isWrong = ex.label === "wrong"; // true for the wrong example
          const isActive = active === ex.label; // true while this avatar is speaking
          const showBubble = isActive || done[ex.label]; // show bubble while speaking or after
          const bubbleText = ex.text // format text for the speech bubble
            .replace(/ \| /g, " ⏸ ") // show pauses as ⏸
            .replace(/\{hmm\}/g, "hmm…") // show {hmm} as hmm…
            .replace(/\{uh\}/g, "uh…") // show {uh} as uh…
            .replace(/\{um\}/g, "um…"); // show {um} as um…
          return ( // one avatar column
            <div key={ex.label} className="flex flex-col items-center"> {/* center avatar and text */}
              <motion.button // tappable avatar button
                type="button" // prevent form submit
                onClick={() => handleTap(ex)} // tap to start or stop speech
                className="!mt-0 flex w-full flex-col items-center !rounded-2xl !bg-white/20 !p-3 !text-white hover:!bg-white/30" // translucent card button
                animate={isActive ? { y: [0, -8, 0], scale: [1, 1.08, 1] } : { y: 0, scale: 1 }} // bounce while speaking
                transition={isActive ? { duration: 0.6, repeat: Infinity } : { duration: 0.2 }} // repeat bounce until stopped
              >
                <span className="text-5xl">{isWrong ? "😵‍💫" : "😎"}</span> {/* cartoon emoji face */}
                <span className="mt-1 text-xs font-bold uppercase tracking-wide">{isWrong ? "Wrong way" : "Right way"}</span> {/* avatar label */}
              </motion.button>
              {showBubble && ( // speech bubble shown after tapping
                <div className="mt-2 w-full rounded-xl bg-white p-2.5 text-xs font-normal text-slate-800 shadow"> {/* white speech bubble */}
                  {bubbleText} {/* spoken text with ⏸ and filler markers */}
                </div>
              )}
              {done[ex.label] && ( // tip shown after speaking finishes
                <p className="mt-1.5 text-center text-xs font-medium opacity-95">{ex.tip}</p> // helpful tip under avatar
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
} // end of VoiceDemoCard

function CardView({ card, lessonId }: { card: Card; lessonId: string }) { // shows ONE card (like when (card) in Kotlin)
  switch (card.kind) { // check which kind of card this is
    case "hook": // hook card
      return <p>{card.text}</p>; // show its text
    case "concept": // concept card
      return <p>{card.text}</p>; // show its text
    case "flip": // flip card
      return <FlipCard question={card.question} answer={card.answer} />; // use FlipCard
    case "saythis": // don't say / say this (or don't do / do this) card
      return <SayThisCard mode={card.mode} dont={card.dont} say={card.say} />; // use SayThisCard
    case "voicedemo": // voice demo card
      return <VoiceDemoCard title={card.title} examples={card.examples} lessonId={lessonId} />; // use VoiceDemoCard with lessonId
    case "quiz": // quiz card
      return <QuizCard question={card.question} options={card.options} answerIndex={card.answerIndex} />; // use QuizCard
    case "tryit": // try it now card
      return <p>{card.task}</p>; // show the task
    case "recap": // recap card
      return <p>{card.text}</p>; // show the memory trick
  } // end of the switch
} // end of CardView

const kindStyle: Record<Card["kind"], { label: string; icon: string; bg: string }> = { // one style object per card kind (like a Map in Kotlin)
  hook: { label: "The problem", icon: "😬", bg: "from-rose-500 to-orange-500" }, // hook: warm red-orange
  concept: { label: "The idea", icon: "💡", bg: "from-amber-500 to-yellow-500" }, // concept: yellow
  flip: { label: "Flip card", icon: "🔄", bg: "from-sky-500 to-indigo-500" }, // flip: blue
  saythis: { label: "Don't say / Say this", icon: "🗣️", bg: "from-teal-500 to-emerald-500" }, // saythis: green
  voicedemo: { label: "Hear it", icon: "🎧", bg: "from-indigo-500 to-cyan-500" }, // voicedemo: indigo-cyan
  quiz: { label: "Quick quiz", icon: "🎯", bg: "from-purple-500 to-fuchsia-500" }, // quiz: purple
  tryit: { label: "Try it now", icon: "⚡", bg: "from-orange-500 to-red-500" }, // tryit: orange
  recap: { label: "Remember", icon: "🏆", bg: "from-pink-500 to-purple-600" }, // recap: pink
}; // end of kindStyle

const slide = { // how a card enters and leaves (like animation specs in Compose)
  enter: (d: number) => ({ x: d * 60, opacity: 0 }), // new card starts to the side, invisible
  center: { x: 0, opacity: 1 }, // new card rests in the middle, visible
  exit: (d: number) => ({ x: d * -60, opacity: 0 }), // old card leaves to the opposite side
}; // end of slide

type Props = { lesson: FlashLesson }; // the input: one flashcard lesson

export default function LessonPlayer({ lesson }: Props) { // the player component
  const [index, setIndex] = useState(0); // which card we are on
  const [dir, setDir] = useState(1); // slide direction: 1 = forward, -1 = back
  const [finished, setFinished] = useState(false); // true when the user clicks Finish
  const total = lesson.cards.length; // how many cards the lesson has
  const card = lesson.cards[index]; // the card we are on right now
  const isLast = index === total - 1; // true when on the last card
  const percent = finished ? 100 : ((index + 1) / total) * 100; // progress in percent (100% when finished)

  const go = (step: number) => { // move to another card
    setDir(step); // remember which way we are moving
    setIndex(index + step); // change the card index
  }; // end of go

  const replay = () => { // restart the lesson from card 1
    setFinished(false); // hide the finish screen
    setDir(-1); // slide direction back to start
    setIndex(0); // jump back to the first card
  }; // end of replay

  return ( // what shows on screen
    <div className="mx-auto max-w-md p-4"> {/* centred column, like a phone screen */}
      <h2 className="text-2xl font-bold">{lesson.title}</h2> {/* big lesson title */}
      <div className="mt-3 h-2 w-full overflow-hidden rounded-full bg-gray-200"> {/* grey progress track */}
        <motion.div className="h-full rounded-full bg-green-500" animate={{ width: `${percent}%` }} transition={{ type: "spring", stiffness: 120, damping: 20 }} /> {/* green bar with a springy fill */}
      </div>
      <p className="mt-1 text-sm text-gray-500">{finished ? "All done" : `Card ${index + 1} of ${total}`}</p> {/* small counter */}

      <div className={`relative mt-4 min-h-[280px] overflow-hidden rounded-3xl bg-gradient-to-br ${finished ? "from-green-500 to-emerald-600" : kindStyle[card.kind].bg} p-6 text-white shadow-xl transition-colors`}> {/* card colour depends on finish state or card kind */}
        {finished ? ( // show the finish screen in place of the card
          <motion.div // fade in the finish screen
            initial={{ opacity: 0, scale: 0.95 }} // start slightly small
            animate={{ opacity: 1, scale: 1 }} // grow to full size
            className="flex min-h-[232px] flex-col items-center justify-center text-center" // center everything vertically and horizontally
          >
            <span className="text-5xl">🎉</span> {/* big celebration emoji */}
            <h3 className="mt-3 text-2xl font-bold">Lesson complete!</h3> {/* completion heading */}
            <p className="mt-1 text-base font-medium text-white/95">{lesson.title}</p> {/* lesson title */}
            <p className="mt-1 text-sm text-white/85">{total} cards done</p> {/* total cards completed */}
            <div className="mt-5 flex flex-wrap justify-center gap-3"> {/* action buttons row */}
              <button type="button" onClick={replay} className="rounded-xl bg-white px-4 py-2 text-sm font-semibold text-green-700 hover:bg-white/90">Replay lesson</button> {/* restart from card 1 */}
              <Link to="/learn" className="rounded-xl bg-white/20 px-4 py-2 text-sm font-semibold text-white hover:bg-white/30">Back to Learn</Link> {/* go back to Learn page */}
            </div>
          </motion.div>
        ) : ( // normal card view
          <AnimatePresence mode="wait" custom={dir} initial={false}> {/* lets the old card animate out before the new one comes in */}
            <motion.div // the sliding card content
              key={index} // new key = new card, which triggers the animation
              custom={dir} // pass the direction to the slide spec
              variants={slide} // use the enter / center / exit spec above
              initial="enter" // start in the enter state
              animate="center" // move to the center state
              exit="exit" // leave using the exit state
              transition={{ duration: 0.25 }} // animation length
            >
              <span className="inline-block rounded-full bg-white/20 px-3 py-1 text-xs font-semibold">{kindStyle[card.kind].icon} {kindStyle[card.kind].label}</span> {/* pill with the card icon and type */}
              <div className="mt-4 text-lg font-medium [&_button]:mt-3 [&_button]:rounded-xl [&_button]:bg-white [&_button]:px-4 [&_button]:py-2 [&_button]:text-purple-700 [&_button:disabled]:opacity-70"> {/* text size + style every button inside */}
                <CardView card={card} lessonId={lesson.id} /> {/* the current card content */}
              </div>
            </motion.div>
          </AnimatePresence>
        )}
        {(finished || card.kind === "recap") && <Confetti key={finished ? "done" : index} />} {/* confetti on recap card and finish screen */}
      </div>

      {!finished && ( // hide Back and Next buttons on the finish screen
        <div className="mt-4 flex justify-between"> {/* row for the two nav buttons */}
          <motion.button whileTap={{ scale: 0.92 }} className="rounded-xl border px-5 py-2 disabled:opacity-40" onClick={() => go(-1)} disabled={index === 0}>Back</motion.button> {/* back button with a press effect */}
          <motion.button whileTap={{ scale: 0.92 }} className="rounded-xl bg-green-600 px-5 py-2 text-white" onClick={() => (isLast ? setFinished(true) : go(1))}>{isLast ? "Finish" : "Next"}</motion.button> {/* Finish on last card, Next otherwise */}
        </div>
      )}
    </div>
  );
}
