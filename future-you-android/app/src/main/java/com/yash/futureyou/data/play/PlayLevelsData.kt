package com.yash.futureyou.data.play

/**
 * Complete verbatim port of frontend/src/data/playLevels.ts:
 * - 18 levels in exact ladder order
 * - All game configurations, prompts, phrases, quizzes, ordering puzzles, choices, emotions, topics, challenges
 * - All 18 step-by-step guides & game how-to instructions
 * - 10 player mastery ranks
 * - 35 badges (18 level + 12 task + 4 streak/skill + 1 milestone)
 */
object PlayLevelsData {

    private val gameHowTo: Map<GameKind, String> = mapOf(
        GameKind.SWIPE_QUIZ to "Fast game: each card shows a statement. Tap \"Power move\" if the statement follows the rule, \"Trap\" if it breaks it. You have 8 seconds per question. 3 hearts — a wrong answer or a timeout costs one. Your streak (Flame) adds points; the confidence meter tracks correct/total.",
        GameKind.LISTENING_QUIZ to "Fast game: each card plays a short clip. Tap \"Power move\" if the statement follows the rule, \"Trap\" if it breaks it. You have 8 seconds per question. 3 hearts — a wrong answer or a timeout costs one. Your streak (Flame) adds points; the confidence meter tracks correct/total.",
        GameKind.DRAG_ORDER to "Puzzle game: tap the cards in the correct order (use the hint to know what each card means). Check the order to score; accuracy = correct positions / total.",
        GameKind.KARAOKE to "Performance game: say each line out loud, then tap \"Nailed it - next line\". Clear all lines to win.",
        GameKind.BREATHING to "Sync game: follow the circle and tap when the breath changes (4 beats: in 4s, out 6s, in 4s, out 6s). Tap near each change; missed beats lower the score.",
        GameKind.POSTURE_HOLD to "Hold game: hold each posture cue for 8 seconds (one at a time).",
        GameKind.FILLER_HUNT to "Find game: tap every filler word (um, uh, like, you know…) before time runs out (20s). Wrong taps reduce the score.",
        GameKind.SAY_THREE_WAYS to "Say game: say the fixed line in each of the 3 ways (one per emotion), then tap each when done.",
        GameKind.PITCH_BUILDER to "Choice game: pick the strongest real-life line (1 best answer). A wrong pick shows the correct one.",
        GameKind.CURVEBALL to "Roulette game: spin the wheel to get a surprise topic, then answer it out loud within 5 seconds."
    )

    val allLevels: List<PlayLevel> = listOf(
        // ---------------- EASY (1-5) ----------------
        PlayLevel(
            id = "level-calm-grounded",
            level = 1,
            title = "Calm & Grounded",
            tagline = "Reset your nerves before you speak",
            category = "Easy - Calm",
            difficulty = 1,
            prompt = "Before confidence comes calm. Turn your camera on, breathe slow, and let Mochi coach your posture in real time. This is your pre-speaking power-up.",
            task = PlayTask(
                type = PlayTaskType.COMPOSURE,
                durationSec = 45,
                title = "Calm Reset",
                instruction = "Camera on. Breathe in for 4, out for 6. Follow the live posture tips and say one calm line out loud."
            ),
            game = PlayGame(
                kind = GameKind.BREATHING,
                label = "Calm Sync Mission",
                summary = "Live camera + breathing game: sync your breaths, hit the beats, and follow real-time coach tips to unlock calm power.",
                camera = CameraMode.LIVE,
                needsMic = true,
                speakSeconds = 45,
                prompt = "Sync with the circle, tap each breath change, and follow the live coach tips on camera. Then say one calm line.",
                challenges = listOf(
                    "Are you sitting straight? Gently lift your chest and sit tall.",
                    "Drop your shoulders down — unclench them.",
                    "Chin level. Look softly ahead, not down.",
                    "Hands relaxed on your lap. No tight fists.",
                    "Breathe out slowly. Face soft. You are ready."
                ),
                howToPlay = gameHowTo.getValue(GameKind.BREATHING)
            ),
            guide = PlayGuide(
                confidence = "Calm your body before you speak so nerves do not take over.",
                steps = listOf(
                    "Follow the breathing circle: in for 4, out for 6.",
                    "Drop your shoulders and sit tall.",
                    "Pause for one beat before your first word.",
                    "Say one calm line out loud — slow and clear."
                ),
                example = "Breathe in... breathe out... \"I am calm, and I am ready to speak.\""
            ),
            durationTargetSec = 45,
            focusMetrics = listOf("calm", "breathing", "presence"),
            unlockAfterScore = 60,
            xpReward = 40,
            badge = "Calm Starter"
        ),
        PlayLevel(
            id = "level-build-confidence",
            level = 2,
            title = "Build Your Confidence",
            tagline = "Myth-buster: what actually builds confidence?",
            category = "Easy - Confidence",
            difficulty = 2,
            prompt = "Confidence is built, not found. Beat the myth-buster game: spot the real power moves fast, keep your streak alive, and don't lose your hearts.",
            task = PlayTask(
                type = PlayTaskType.CONVERSATION,
                durationSec = 60,
                title = "Confidence Power-Up",
                instruction = "Play the myth-buster: decide fast — power move or trap? Keep your streak and protect your 3 hearts."
            ),
            game = PlayGame(
                kind = GameKind.SWIPE_QUIZ,
                label = "Myth-Buster Blitz",
                summary = "A fast card game: spot real confidence power moves, dodge the traps, keep your streak alive.",
                camera = CameraMode.NONE,
                needsMic = false,
                speakSeconds = 0,
                quiz = listOf(
                    QuizItem("Confidence grows when I try something and succeed at it.", true, "Yes — mastery experience is the strongest confidence builder."),
                    QuizItem("I should wait until I feel 100% ready before speaking.", false, "Trap. Waiting feeds fear. Small action builds confidence."),
                    QuizItem("Seeing someone like me succeed can boost my confidence.", true, "Yes — real examples show it is possible for you too."),
                    QuizItem("One mistake means I am bad at speaking forever.", false, "Trap. A mistake is practice data, not your identity."),
                    QuizItem("Slow breathing and a pause can calm nerves before speaking.", true, "Yes — managing nerves is a skill you can practice."),
                    QuizItem("Comparing today with my past self helps me see progress.", true, "Yes — reflection builds real confidence."),
                    QuizItem("I need to be perfect to sound confident.", false, "Trap. Clear and real beats perfect."),
                    QuizItem("Avoiding speaking keeps me safe and confident.", false, "Trap. Avoiding shrinks confidence; trying grows it.")
                ),
                howToPlay = gameHowTo.getValue(GameKind.SWIPE_QUIZ)
            ),
            guide = PlayGuide(
                confidence = "Build confidence by taking small actions, not by waiting to feel ready.",
                steps = listOf(
                    "Read each statement on the card.",
                    "Tap \"Builds confidence\" or \"Does not\".",
                    "Read the reason — that is your mindset tip.",
                    "Finish all cards to lock in your confidence spark."
                ),
                example = "\"I do not need to be perfect. One small try is how confidence grows.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("confidence", "mindset"),
            unlockAfterScore = 55,
            xpReward = 50,
            badge = "Confidence Spark"
        ),
        PlayLevel(
            id = "level-1",
            level = 3,
            title = "Tongue Twisters",
            tagline = "Warm up your mouth like a game boss",
            category = "Easy - Articulation",
            difficulty = 3,
            prompt = "Warm up your voice before you speak. Read tongue twisters slow, then fast. Clear beats messy — and comebacks count.",
            task = PlayTask(
                type = PlayTaskType.ARTICULATION,
                durationSec = 45,
                title = "Twist & Speak",
                instruction = "Say at least five tongue twisters out loud — slow first, then faster. The words stay on screen."
            ),
            game = PlayGame(
                kind = GameKind.KARAOKE,
                label = "Tongue Twister Karaoke",
                summary = "A playful warm-up: read, speed up, and beat the tongue-twist boss.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 45,
                phrases = listOf(
                    "Unique New York",
                    "Red lorry, yellow lorry",
                    "I scream, you scream, we all scream for ice cream",
                    "She sells seashells by the seashore",
                    "Peter Piper picked a peck of pickled peppers",
                    "How much wood would a woodchuck chuck",
                    "Six sleek swans swam swiftly south"
                ),
                prompt = "Beat the tongue-twist boss: say at least five lines. Start slow, then go faster.",
                challenges = listOf(
                    "Do one line super slow — every word crystal clear.",
                    "Do one line faster without tripping.",
                    "Smile while you speak (it relaxes your mouth).",
                    "Finish your clearest line with a confident pause.",
                    "Try your hardest line twice — your comeback take counts."
                ),
                howToPlay = gameHowTo.getValue(GameKind.KARAOKE)
            ),
            guide = PlayGuide(
                confidence = "Warm up your voice so nerves do not turn into mumbling or rushing.",
                steps = listOf(
                    "Take one slow breath in, then out — calm start.",
                    "Read each twister out loud (the list stays on screen).",
                    "Go slow first, then speed up like a game round.",
                    "Do a redo if you trip — your comeback take counts."
                ),
                example = "Slow: \"Unique New York.\" Faster: \"Unique New York, Unique New York.\" Clear beats fast."
            ),
            durationTargetSec = 45,
            focusMetrics = listOf("clarity", "articulation"),
            unlockAfterScore = 58,
            xpReward = 50,
            badge = "Twister Tongue"
        ),
        PlayLevel(
            id = "level-2",
            level = 4,
            title = "The 7 Cs of Communication",
            tagline = "Make every word count",
            category = "Easy - Clarity",
            difficulty = 4,
            prompt = "Play the 7 Cs check: spot which lines are clear, complete and kind — and which ones are messy.",
            task = PlayTask(
                type = PlayTaskType.CLARITY,
                durationSec = 30,
                title = "Seven-Check",
                instruction = "Judge each line by the 7 Cs: clear, complete, concrete, correct, concise, considerate, courteous."
            ),
            game = PlayGame(
                kind = GameKind.SWIPE_QUIZ,
                label = "7 Cs Swipe Quest",
                summary = "Quick picks: is this message clean or confusing?",
                camera = CameraMode.NONE,
                needsMic = false,
                speakSeconds = 0,
                quiz = listOf(
                    QuizItem("\"The meeting is at 3 PM in Room 2.\"", true, "Clear, concrete and correct."),
                    QuizItem("\"We should maybe do something soon-ish, if that works?\"", false, "Vague and unsure — fails clarity and concision."),
                    QuizItem("\"Your report was late again because you never plan.\"", false, "Blames the person — not courteous or considerate."),
                    QuizItem("\"I will send the draft by Friday and flag the two open questions.\"", true, "Complete, concrete and courteous."),
                    QuizItem("\"Our app is better than theirs, obviously.\"", false, "No evidence — not concrete or correct."),
                    QuizItem("\"Quick recap: one goal, two owners, three deadlines.\"", true, "Concise, clear and complete."),
                    QuizItem("\"Can you repeat that? I zoned out.\"", false, "Honest, but not considerate.")
                ),
                howToPlay = gameHowTo.getValue(GameKind.SWIPE_QUIZ)
            ),
            guide = PlayGuide(
                confidence = "Say what you mean in one clean shot, so you stop second-guessing yourself.",
                steps = listOf(
                    "Read the sentence on the card.",
                    "Tap \"Fits\" if it follows the 7 Cs, or \"Not quite\" if it breaks them.",
                    "Read the one-line reason — that is your quick lesson.",
                    "Finish all seven cards to score your clarity streak."
                ),
                example = "\"I will send the draft by Friday and flag two open questions.\" — clear, concrete, courteous."
            ),
            durationTargetSec = 30,
            focusMetrics = listOf("clarity", "structure"),
            unlockAfterScore = 60,
            xpReward = 55,
            badge = "Seven-C Master"
        ),
        PlayLevel(
            id = "level-3",
            level = 5,
            title = "Starting a Conversation",
            tagline = "Skip the boring small talk",
            category = "Easy - Connection",
            difficulty = 5,
            prompt = "Your mission: open a real conversation. Use a \"me-too\" moment, a unique compliment, or a simple opinion question — warm, curious, human.",
            task = PlayTask(
                type = PlayTaskType.CONVERSATION,
                durationSec = 60,
                title = "Open Strong",
                instruction = "Start a conversation with a real opener and keep it warm for 60 seconds. No boring small talk."
            ),
            game = PlayGame(
                kind = GameKind.PITCH_BUILDER,
                label = "Pick the Opener",
                summary = "Choose the warmest opener, then run a friendly 60-second conversation mission.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                choices = listOf(
                    ChoiceItem("\"I loved your talk on habits — what made you start?\"", true),
                    ChoiceItem("\"So... what do you do?\""),
                    ChoiceItem("\"You look tired. Long week?\"")
                ),
                prompt = "Deliver the opener out loud, then complete the conversation mission. Warm, curious, and specific.",
                challenges = listOf(
                    "Open with a question nobody can answer in one word.",
                    "Use their name once, naturally.",
                    "Share a \"me too\" moment in a single sentence.",
                    "Give a unique compliment about something they did or chose.",
                    "End by asking for a story, not a yes/no answer."
                ),
                howToPlay = gameHowTo.getValue(GameKind.PITCH_BUILDER)
            ),
            guide = PlayGuide(
                confidence = "Start a conversation without waiting until you feel ready.",
                steps = listOf(
                    "Pick the warmest opener from the three choices.",
                    "Say it out loud in your own voice — it does not have to be perfect.",
                    "Cover the five mission challenges; tap each one as you do it.",
                    "Use the full 60 seconds. Pauses are allowed."
                ),
                example = "\"Hey, I loved your talk on habits — what made you start? I tried building one too, and mine died by Thursday.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("confidence", "connection"),
            unlockAfterScore = 55,
            xpReward = 60,
            badge = "Conversation Opener"
        ),
        // ---------------- MEDIUM (6-12) ----------------
        PlayLevel(
            id = "level-4",
            level = 6,
            title = "Eye Contact & Body Language",
            tagline = "Presence speaks before you do",
            category = "Medium - Presence",
            difficulty = 6,
            prompt = "Your body talks first. Sit tall, soften your shoulders, keep your chin level, and hold steady eye contact. Calm presence = confidence.",
            task = PlayTask(
                type = PlayTaskType.EYE_CONTACT,
                durationSec = 32,
                title = "Tall & Clear",
                instruction = "Hold each posture cue for 8 seconds — tall spine, shoulders down, chin level, feet planted."
            ),
            game = PlayGame(
                kind = GameKind.POSTURE_HOLD,
                label = "Presence Power-Up",
                summary = "Four posture checkpoints. Record your take so you can review your presence.",
                camera = CameraMode.RECORD,
                needsMic = false,
                speakSeconds = 32,
                prompt = "Power up your presence: breathe, reset, then hold each cue steady. Record yourself holding tall so you can see your confidence.",
                challenges = listOf(
                    "Sit tall — imagine a string lifting the crown of your head.",
                    "Let your shoulders drop away from your ears.",
                    "Keep your chin level and your face soft (friendly, not frozen).",
                    "Plant both feet and keep your hands visible and still."
                ),
                howToPlay = gameHowTo.getValue(GameKind.POSTURE_HOLD)
            ),
            guide = PlayGuide(
                confidence = "Feel calm and look steady, even when you feel watched.",
                steps = listOf(
                    "Check the camera preview (or use the tall-meter).",
                    "Hold each checkpoint for 8 seconds — one cue at a time.",
                    "Keep breathing; do not freeze or lock your jaw.",
                    "Finish all four to lock in your presence power-up."
                ),
                example = "In your head: \"Tall spine. Shoulders down. Chin level. Feet planted.\" One cue at a time."
            ),
            durationTargetSec = 45,
            focusMetrics = listOf("eye contact", "posture", "confidence"),
            unlockAfterScore = 58,
            xpReward = 65,
            badge = "Presence Pro"
        ),
        PlayLevel(
            id = "level-5",
            level = 7,
            title = "Voice 3P — Pitch, Pace, Pause",
            tagline = "Make your voice play, not panic",
            category = "Medium - Voice",
            difficulty = 7,
            prompt = "Play with your voice: pitch, pace, pause — plus energy, volume and a smile. Your voice is an instrument.",
            task = PlayTask(
                type = PlayTaskType.VOICE,
                durationSec = 60,
                title = "Three-P Tune",
                instruction = "Use the 3 Ps for 60 seconds: vary pitch, keep a steady pace, and pause before important words."
            ),
            game = PlayGame(
                kind = GameKind.SAY_THREE_WAYS,
                label = "Voice Remix",
                summary = "Say one line three ways, then run a fun voice workout with energy and pace.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                emotions = listOf("Happy", "Calm", "Confident"),
                prompt = "Remix the same line three ways, then run the voice workout. Smile — your voice can hear it.",
                challenges = listOf(
                    "Say the same sentence in three emotions (happy, calm, confident).",
                    "Pause for a full second before your key word.",
                    "Speed up for excitement, then slow down for the important point.",
                    "Drop your pitch on the final word to sound sure.",
                    "Finish with one line full of energy (but still clear)."
                ),
                howToPlay = gameHowTo.getValue(GameKind.SAY_THREE_WAYS)
            ),
            guide = PlayGuide(
                confidence = "Sound like you believe yourself — pitch, pace and pause working for you.",
                steps = listOf(
                    "Read the line and pick the emotion it asks for.",
                    "Say the same line happy, then calm, then confident.",
                    "Run the voice workout for 60 seconds and tap each challenge as you do it.",
                    "End with one strong line — clear and full of energy."
                ),
                example = "\"I am fine, thanks for asking.\" Happy: lift pitch. Calm: slow down. Confident: drop pitch on \"fine\" and pause."
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("pitch", "pacing", "pauses"),
            unlockAfterScore = 61,
            xpReward = 70,
            badge = "Voice Artist"
        ),
        PlayLevel(
            id = "level-6",
            level = 8,
            title = "PREP — Structure Your Answer",
            tagline = "Point, Reason, Example, Point",
            category = "Medium - Structure",
            difficulty = 8,
            prompt = "Build a sharp answer like a puzzle: Point, Reason, Example, Point. No rambling — just a clean, confident answer.",
            task = PlayTask(
                type = PlayTaskType.STRUCTURE,
                durationSec = 60,
                title = "PREP Answer",
                instruction = "Answer with PREP: Point, Reason, Example, Point. About 60 seconds."
            ),
            game = PlayGame(
                kind = GameKind.DRAG_ORDER,
                label = "Build the Answer",
                summary = "Tap the PREP cards into the right order, then deliver your answer.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                order = listOf(
                    OrderItem("point", "Point", "State your answer in one line."),
                    OrderItem("reason", "Reason", "Explain why you think it."),
                    OrderItem("example", "Example", "Give one concrete proof."),
                    OrderItem("point2", "Point again", "Restate the answer, stronger.")
                ),
                prompt = "Answer out loud: \"Should remote work be the default?\" Use PREP and beat the ramble monster.",
                challenges = listOf(
                    "Give your Point in one sentence — no warm-up.",
                    "Back it with one Reason, not three.",
                    "Add one concrete Example (a number or a real moment).",
                    "Restate the Point in different words.",
                    "Bonus round: do it again in 20 seconds — tighter."
                ),
                howToPlay = gameHowTo.getValue(GameKind.DRAG_ORDER)
            ),
            guide = PlayGuide(
                confidence = "Answer on the spot without rambling or over-explaining.",
                steps = listOf(
                    "Tap the PREP cards into the right order.",
                    "Read the question on screen.",
                    "Answer out loud: Point, Reason, Example, Point again.",
                    "Bonus: try the 20-second tight version."
                ),
                example = "\"Yes, remote work should be the default. It saves commuting time and our team shipped faster last quarter. So yes — make it the default, with one team day.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("structure", "clarity"),
            unlockAfterScore = 64,
            xpReward = 75,
            badge = "PREP Master"
        ),
        PlayLevel(
            id = "level-7",
            level = 9,
            title = "Listen Like a Pro",
            tagline = "Hear people, not just words",
            category = "Medium - Listening",
            difficulty = 9,
            prompt = "Listening is a confidence superpower. Spot the responses that truly listen, then echo a real conversation back with empathy.",
            task = PlayTask(
                type = PlayTaskType.LISTENING,
                durationSec = 60,
                title = "Echo & Empathize",
                instruction = "Retell a recent conversation, echo a key phrase, and show you understood the feeling. 60 seconds."
            ),
            game = PlayGame(
                kind = GameKind.LISTENING_QUIZ,
                label = "Listen Like a Pro",
                summary = "Spot the response that actually listens, then try your own echo out loud.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                quiz = listOf(
                    QuizItem("\"So what I hear is: you felt rushed when the deadline moved.\"", true, "Reflects the feeling and the fact."),
                    QuizItem("\"Anyway, back to my point...\"", false, "Steamrolls the other person."),
                    QuizItem("\"That happened to me too — one time I...\"", false, "Turns the focus back to you."),
                    QuizItem("\"You said the client kept changing scope. That sounds exhausting.\"", true, "Echoes their words and names the feeling."),
                    QuizItem("\"You are overreacting.\"", false, "Dismisses the feeling.")
                ),
                prompt = "Echo a real recent conversation, then cover the listening challenges — 60 seconds.",
                challenges = listOf(
                    "Summarise what the other person said in one line.",
                    "Echo one exact phrase they used.",
                    "Name their feeling out loud.",
                    "Ask one follow-up that goes deeper.",
                    "Hold your own opinion until the very end (hard mode!)."
                ),
                howToPlay = gameHowTo.getValue(GameKind.LISTENING_QUIZ)
            ),
            guide = PlayGuide(
                confidence = "Make people feel heard, so you stop worrying about what to say next.",
                steps = listOf(
                    "Read each response card.",
                    "Tap \"Listens\" or \"Does not listen\".",
                    "Read the reason — that is the listening trick.",
                    "Then say your own echo out loud for 60 seconds."
                ),
                example = "\"So what I hear is: the deadline moved and you felt rushed. That sounds exhausting. What would help most right now?\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("listening", "empathy"),
            unlockAfterScore = 67,
            xpReward = 80,
            badge = "Active Listener"
        ),
        PlayLevel(
            id = "level-8",
            level = 10,
            title = "Five Habits to Stop",
            tagline = "Drop what holds you back",
            category = "Medium - Habits",
            difficulty = 10,
            prompt = "Name one habit that holds you back — and replace it with a power move. Small change, big confidence.",
            task = PlayTask(
                type = PlayTaskType.HABITS,
                durationSec = 60,
                title = "Habit Break",
                instruction = "Name one habit you are dropping and the replacement behaviour you will use. 60 seconds, honest and direct."
            ),
            game = PlayGame(
                kind = GameKind.FILLER_HUNT,
                label = "Habit Spotter",
                summary = "Spot the weak habit in the sentence, then commit to your replacement move.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                fillers = "So, um, I basically think, like, maybe I should, uh, kind of start, you know, soon-ish.",
                prompt = "Hunt the weak words, then say your habit-break plan out loud. One habit, one replacement.",
                challenges = listOf(
                    "Name the habit you are dropping in five words or fewer.",
                    "Say the exact moment it usually shows up.",
                    "Describe the cost — who it hurts and how.",
                    "State the replacement behaviour as one clear action.",
                    "Say your commitment line once, strong and clean."
                ),
                howToPlay = gameHowTo.getValue(GameKind.FILLER_HUNT)
            ),
            guide = PlayGuide(
                confidence = "Drop the habits that make you sound unsure of yourself.",
                steps = listOf(
                    "Tap every filler/weak word in the sentence before the timer ends.",
                    "Name one habit you want to stop.",
                    "Say when it shows up and what it costs you.",
                    "Say the replacement behaviour out loud — one clear action."
                ),
                example = "\"I over-explain when I am nervous. From now on I answer in two sentences, then pause and let them ask.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("self-awareness", "confidence"),
            unlockAfterScore = 70,
            xpReward = 85,
            badge = "Habit Breaker"
        ),
        PlayLevel(
            id = "level-clean-speech",
            level = 11,
            title = "Clean Speech",
            tagline = "Replace fillers with power pauses",
            category = "Medium - Clean Speech",
            difficulty = 11,
            prompt = "Fillers happen when your brain runs ahead of your mouth. The fix is simple: pause instead. Clean speech sounds calm and confident.",
            task = PlayTask(
                type = PlayTaskType.HABITS,
                durationSec = 60,
                title = "Clean Speech",
                instruction = "Explain something clearly with as few fillers as you can. Replace fillers with pauses."
            ),
            game = PlayGame(
                kind = GameKind.KARAOKE,
                label = "Clean Speech Challenge",
                summary = "Read the clean lines out loud — no um, no like, just clear pauses.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                phrases = listOf(
                    "My main point is simple.",
                    "The reason this matters is clear.",
                    "Here is one example that proves it.",
                    "Let me pause and think for a second.",
                    "To sum up, this is what I recommend."
                ),
                prompt = "Say each line cleanly. When you feel an \"um\" coming, pause instead. Pauses sound confident.",
                challenges = listOf(
                    "Say one line with zero fillers.",
                    "Replace a filler with a silent pause (count 1 in your head).",
                    "Slow down on the most important word.",
                    "Finish a sentence and stop — no extra \"so yeah\".",
                    "Deliver your cleanest line like you mean it."
                ),
                howToPlay = gameHowTo.getValue(GameKind.KARAOKE)
            ),
            guide = PlayGuide(
                confidence = "Sound calm and clear by replacing fillers with pauses.",
                steps = listOf(
                    "Read the clean lines on screen.",
                    "Say each line out loud — no \"um\", no \"like\".",
                    "When you feel a filler coming, pause instead.",
                    "Finish with your cleanest, most confident line."
                ),
                example = "\"My main point is simple. (pause) Here is one example that proves it.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("clarity", "pacing", "confidence"),
            unlockAfterScore = 72,
            xpReward = 85,
            badge = "Clean Speaker"
        ),
        PlayLevel(
            id = "level-steady-pace",
            level = 12,
            title = "Steady Pace",
            tagline = "Find the pace that lands",
            category = "Medium - Pace",
            difficulty = 12,
            prompt = "Not too fast, not too slow. A steady pace (around 130–170 words per minute) makes you easy to follow and calm to hear.",
            task = PlayTask(
                type = PlayTaskType.VOICE,
                durationSec = 60,
                title = "Steady Pace",
                instruction = "Explain something at an even pace. Pause on key points. No rushing."
            ),
            game = PlayGame(
                kind = GameKind.SAY_THREE_WAYS,
                label = "Pace Meter",
                summary = "Say the same line slow, steady, and energized — then lock in your best pace.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                emotions = listOf("Slow & Clear", "Steady & Natural", "Energized & Sharp"),
                prompt = "Try three paces. Then deliver your message at a steady, easy pace with pauses on key points.",
                challenges = listOf(
                    "Say one line slowly and clearly.",
                    "Say one line at a steady, natural pace.",
                    "Add energy without speeding up into a blur.",
                    "Pause right before your key point.",
                    "Finish at a calm pace — land the last word."
                ),
                howToPlay = gameHowTo.getValue(GameKind.SAY_THREE_WAYS)
            ),
            guide = PlayGuide(
                confidence = "Control your pace so people can follow you and trust your words.",
                steps = listOf(
                    "Say the line slow, then steady, then energized.",
                    "Notice which pace feels clear and natural.",
                    "Deliver your message at a steady pace for 60 seconds.",
                    "Pause before your key point and land the last word."
                ),
                example = "Slow for meaning... steady for clarity... then pause before the key word: \"This — is what matters.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("pacing", "clarity", "pauses"),
            unlockAfterScore = 73,
            xpReward = 85,
            badge = "Pace Master"
        ),
        // ---------------- HARD (13-18) ----------------
        PlayLevel(
            id = "level-9",
            level = 13,
            title = "Storytelling with CAR",
            tagline = "Conflict, Action, Result",
            category = "Hard - Storytelling",
            difficulty = 13,
            prompt = "Tell one sharp story with CAR: Conflict, Action, Result. (Interview version: STAR = Situation, Task, Action, Result.) One arc, no side quests.",
            task = PlayTask(
                type = PlayTaskType.STORYTELLING,
                durationSec = 90,
                title = "CAR Story",
                instruction = "Tell a personal story with a clear Conflict, the Action you took, and the Result. 90 seconds."
            ),
            game = PlayGame(
                kind = GameKind.DRAG_ORDER,
                label = "Story Puzzle",
                summary = "Order the CAR cards, then tell your 90-second story like a mini movie.",
                camera = CameraMode.RECORD,
                needsMic = true,
                speakSeconds = 90,
                order = listOf(
                    OrderItem("conflict", "Conflict", "What went wrong or what was at stake?"),
                    OrderItem("action", "Action", "What did you actually do?"),
                    OrderItem("result", "Result", "How did it end, and what changed?")
                ),
                prompt = "Tell one personal story — Conflict → Action → Result. Make it feel like a mini movie in 90 seconds.",
                challenges = listOf(
                    "Open with the conflict in one sentence (hook!).",
                    "Raise the stakes — what did you stand to lose?",
                    "Describe the one action you took.",
                    "Give the result with a concrete detail.",
                    "End on what changed in you (the hero moment)."
                ),
                howToPlay = gameHowTo.getValue(GameKind.DRAG_ORDER)
            ),
            guide = PlayGuide(
                confidence = "Hold attention with one clear story instead of rambling in circles.",
                steps = listOf(
                    "Tap the CAR cards into order: Conflict, Action, Result.",
                    "Tell one real story on camera — not a made-up one.",
                    "Use the five challenges to keep it tight (hook, stakes, action, result, change).",
                    "Aim for the full 90 seconds with one arc and no side stories."
                ),
                example = "\"I froze during my first presentation. I rehearsed one slide at a time for a week. By Friday I presented without notes and got the project.\""
            ),
            durationTargetSec = 90,
            focusMetrics = listOf("storytelling", "structure", "pacing"),
            unlockAfterScore = 75,
            xpReward = 100,
            badge = "CAR Storyteller"
        ),
        PlayLevel(
            id = "level-10",
            level = 14,
            title = "Using Humor",
            tagline = "Be memorable, not forced",
            category = "Hard - Humor",
            difficulty = 14,
            prompt = "Add one light, relatable funny line to a story. Read the room, never punch down, and keep it short. Warm beats loud.",
            task = PlayTask(
                type = PlayTaskType.HUMOR,
                durationSec = 60,
                title = "Light Touch",
                instruction = "Tell a short story and land one light, relatable funny line. Warm, never mean. 60 seconds."
            ),
            game = PlayGame(
                kind = GameKind.PITCH_BUILDER,
                label = "Pick the Punchline",
                summary = "Choose the line that lands warm, then deliver it like a natural.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                choices = listOf(
                    ChoiceItem("\"I have the confidence of a browser with 47 tabs open.\"", true),
                    ChoiceItem("\"You would know — you are basically the expert at failing.\""),
                    ChoiceItem("\"Laugh. That was a joke.\"")
                ),
                prompt = "Pick the warm punchline, deliver it, then build a tiny story around it. Keep it human.",
                challenges = listOf(
                    "Set up the story in two sentences.",
                    "Land one self-deprecating line — never target someone else.",
                    "Pause after the punchline and let it breathe.",
                    "Keep a straight face for one beat (comic timing!).",
                    "Bring it back to a warm, human point."
                ),
                howToPlay = gameHowTo.getValue(GameKind.PITCH_BUILDER)
            ),
            guide = PlayGuide(
                confidence = "Be warm and memorable without forcing a joke or putting anyone down.",
                steps = listOf(
                    "Pick the punchline that lands warm, not mean.",
                    "Deliver it in your own voice.",
                    "Tell a short story that sets it up.",
                    "Pause after the punchline — let the moment land."
                ),
                example = "\"I have the confidence of a browser with 47 tabs open — half of them are just searching how to be confident.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("tone", "timing", "likability"),
            unlockAfterScore = 76,
            xpReward = 105,
            badge = "Warm Wit"
        ),
        PlayLevel(
            id = "level-11",
            level = 15,
            title = "Staying Calm in Conflict",
            tagline = "Respond, don't react",
            category = "Hard - Composure",
            difficulty = 15,
            prompt = "When things get tense, calm is your power move. Turn camera on, breathe, and let Mochi coach your posture while you prepare your calm response.",
            task = PlayTask(
                type = PlayTaskType.COMPOSURE,
                durationSec = 90,
                title = "Calm Response",
                instruction = "Camera on. Breathe, follow the live coach tips, then deliver one clear boundary. 90 seconds."
            ),
            game = PlayGame(
                kind = GameKind.BREATHING,
                label = "Calm & Grounded",
                summary = "Live camera + breathing: calm your body, then deliver your boundary.",
                camera = CameraMode.LIVE,
                needsMic = true,
                speakSeconds = 90,
                prompt = "Calm your body first with the live coach, then say the tough line calmly. 4P: Pause, Process, Plan, Proceed.",
                challenges = listOf(
                    "Sit tall and relax your shoulders before you answer.",
                    "Chin level — look steady, not aggressive.",
                    "Pause for three full seconds before you answer.",
                    "State your boundary once — no justifying.",
                    "Offer one next step that keeps the peace."
                ),
                howToPlay = gameHowTo.getValue(GameKind.BREATHING)
            ),
            guide = PlayGuide(
                confidence = "Stay calm and hold your boundary when someone pushes you.",
                steps = listOf(
                    "Follow the breathing circle: in for 4, out for 6.",
                    "Tap the beat each time the breath changes.",
                    "Say the tense line out loud, calmly.",
                    "Use 4P (Pause, Process, Plan, Proceed) and the broken-record move."
                ),
                example = "\"I hear you. I still need us to keep this respectful. Let us take five minutes, then finish the handover.\""
            ),
            durationTargetSec = 90,
            focusMetrics = listOf("composure", "calm", "boundaries"),
            unlockAfterScore = 80,
            xpReward = 115,
            badge = "Conflict Cool"
        ),
        PlayLevel(
            id = "level-12",
            level = 16,
            title = "Thinking Fast Under Pressure",
            tagline = "Think fast, stay clear",
            category = "Hard - Pressure",
            difficulty = 16,
            prompt = "A surprise topic. Take a 3-second pause, use 3-2-1 (3 steps, 2 examples, 1 takeaway), and if you stumble — restart clean.",
            task = PlayTask(
                type = PlayTaskType.PRESSURE,
                durationSec = 90,
                title = "Fast & Clear",
                instruction = "Take a 3-second pause, then speak on the spot using the 3-2-1 rule. Stay calm and keep one solid point."
            ),
            game = PlayGame(
                kind = GameKind.CURVEBALL,
                label = "Curveball Roulette",
                summary = "Spin for a surprise topic, get 5 seconds, then answer on the spot.",
                camera = CameraMode.RECORD,
                needsMic = true,
                speakSeconds = 90,
                topics = listOf(
                    "A skill you learned the hard way",
                    "The best advice you ignored",
                    "A tiny habit that changed your day",
                    "Something you changed your mind about",
                    "A moment you had to think fast",
                    "The most useful thing in your bag"
                ),
                prompt = "Answer the curveball, then run the pressure challenges. One solid point beats a perfect speech.",
                challenges = listOf(
                    "Pause three seconds — do not fill the silence (power move).",
                    "Give three quick steps on the topic.",
                    "Name two types or examples.",
                    "Close with one solid takeaway.",
                    "If you stumble, restart with one clean sentence — no apology."
                ),
                howToPlay = gameHowTo.getValue(GameKind.CURVEBALL)
            ),
            guide = PlayGuide(
                confidence = "Think on your feet without panicking or freezing.",
                steps = listOf(
                    "Spin for a surprise topic.",
                    "Take a full three-second pause before you speak (silence is a power move).",
                    "Use 3-2-1: three steps, two examples, one takeaway.",
                    "If you stumble, restart with one clean sentence — no apology."
                ),
                example = "\"Three things: write it down, cut it in half, say it out loud. Two examples: a pitch and a toast. One takeaway: simple beats clever.\""
            ),
            durationTargetSec = 90,
            focusMetrics = listOf("spontaneity", "composure", "clarity"),
            unlockAfterScore = 82,
            xpReward = 120,
            badge = "Pressure Thinker"
        ),
        PlayLevel(
            id = "level-pitch-command",
            level = 17,
            title = "Pitch Command",
            tagline = "Sell your idea in under a minute",
            category = "Hard - Pitch",
            difficulty = 17,
            prompt = "Your elevator pitch: Who, What, Why, Ask. Short, sharp, confident. You are not begging — you are offering value.",
            task = PlayTask(
                type = PlayTaskType.STRUCTURE,
                durationSec = 60,
                title = "Pitch Builder",
                instruction = "Deliver a short pitch in under a minute: Who, What, Why, Ask."
            ),
            game = PlayGame(
                kind = GameKind.PITCH_BUILDER,
                label = "Pitch Builder",
                summary = "Pick the strongest pitch opening, then deliver your own 60-second pitch.",
                camera = CameraMode.NONE,
                needsMic = true,
                speakSeconds = 60,
                choices = listOf(
                    ChoiceItem("\"I help students speak clearly, so they feel confident in interviews.\"", true),
                    ChoiceItem("\"So, um, I kind of do this thing, it is hard to explain...\""),
                    ChoiceItem("\"Everyone needs this, trust me, it is the best.\"")
                ),
                prompt = "Build your pitch out loud: Who you help, What you do, Why it matters, and your Ask.",
                challenges = listOf(
                    "Say WHO you are / who you help in one line.",
                    "Say WHAT you do in simple words.",
                    "Say WHY it matters (the real benefit).",
                    "End with a clear ASK (one action).",
                    "Deliver the whole pitch in under 60 seconds — confident finish."
                ),
                howToPlay = gameHowTo.getValue(GameKind.PITCH_BUILDER)
            ),
            guide = PlayGuide(
                confidence = "Pitch your idea clearly so people get it fast and trust you.",
                steps = listOf(
                    "Pick the strongest pitch opening.",
                    "Say WHO you help and WHAT you do.",
                    "Say WHY it matters.",
                    "End with one clear ASK — confident finish."
                ),
                example = "\"I help students speak clearly, so they feel confident in interviews. I coach them with short daily practice. If you want to sound ready, try one session with me.\""
            ),
            durationTargetSec = 60,
            focusMetrics = listOf("structure", "confidence", "clarity"),
            unlockAfterScore = 84,
            xpReward = 130,
            badge = "Pitch Pro"
        ),
        PlayLevel(
            id = "level-full-command",
            level = 18,
            title = "Full Command",
            tagline = "The final boss — bring it all together",
            category = "Hard - Mastery",
            difficulty = 18,
            prompt = "Final boss: a full mock interview answer. First impression, structure, strong close. This is everything you trained — in one confident performance.",
            task = PlayTask(
                type = PlayTaskType.PRESSURE,
                durationSec = 90,
                title = "Boss Battle",
                instruction = "Give a full interview-style answer: strong opening, structured middle, confident close. 90 seconds."
            ),
            game = PlayGame(
                kind = GameKind.DRAG_ORDER,
                label = "Boss Battle Plan",
                summary = "Order your winning interview moves, then deliver the full answer on camera.",
                camera = CameraMode.RECORD,
                needsMic = true,
                speakSeconds = 90,
                order = listOf(
                    OrderItem("open", "First impression", "Calm, clear opening line."),
                    OrderItem("structure", "Structured answer", "Use PREP/CAR to make your point."),
                    OrderItem("close", "Strong close", "End with confidence and a clear takeaway.")
                ),
                prompt = "Boss battle: answer \"Tell me about yourself\" with a strong opening, structured middle, and confident close.",
                challenges = listOf(
                    "Start with a calm, confident first line (no \"um\").",
                    "Use a clear structure (PREP or CAR) in the middle.",
                    "Show one real example or strength.",
                    "Keep steady pace and eye contact.",
                    "End with a strong close — one clear takeaway."
                ),
                howToPlay = gameHowTo.getValue(GameKind.DRAG_ORDER)
            ),
            guide = PlayGuide(
                confidence = "Bring everything together — calm, clear, structured, and confident.",
                steps = listOf(
                    "Order your boss-battle moves: opening, structure, close.",
                    "Start with a calm first line (no \"um\").",
                    "Give a structured middle with one real example.",
                    "End with a strong close — this is your Future You moment."
                ),
                example = "\"I am someone who turns nervous energy into clear communication. Recently I used PREP to handle a tough question and landed my point. My takeaway: calm structure makes confidence visible.\""
            ),
            durationTargetSec = 90,
            focusMetrics = listOf("confidence", "structure", "presence"),
            unlockAfterScore = 86,
            xpReward = 160,
            badge = "Future You"
        )
    )

    val playerRanks: List<PlayerRank> = listOf(
        PlayerRank(1, "Novice Speaker", 0, 100, "Unlocks Core Video Analysis", "Starting the journey to overcome camera shyness and find your natural speaking voice."),
        PlayerRank(2, "Vocal Explorer", 100, 250, "Unlocks Tone & Emotional Presence Breakdown", "Developing comfort speaking on camera and observing your voice tonality."),
        PlayerRank(3, "Articulate Apprentice", 250, 450, "Unlocks Filler Word Heatmap", "Consciously trimming filler words and structuring thoughts before speaking."),
        PlayerRank(4, "Poised Communicator", 450, 700, "Unlocks Posture & Eye Contact Tracking", "Mastering posture, steady eye contact, and comfortable pauses."),
        PlayerRank(5, "Confident Storyteller", 700, 1000, "Unlocks STAR Method Narrative Guide", "Structuring clear narratives that hook listeners and deliver memorable takeaways."),
        PlayerRank(6, "Dynamic Presenter", 1000, 1400, "Unlocks Pacing & Pitch Modulation Curves", "Modulating energy and pitch dynamically to keep audiences engaged."),
        PlayerRank(7, "Persuasive Speaker", 1400, 1900, "Unlocks Audience Persuasion Index", "Delivering persuasive arguments that move listeners to action."),
        PlayerRank(8, "Stage Commander", 1900, 2500, "Unlocks Impromptu Pressure Drills", "Effortlessly speaking off-the-cuff with zero preparation under pressure."),
        PlayerRank(9, "Charismatic Orator", 2500, 3300, "Unlocks Executive Presence Benchmark", "Radiating executive presence, genuine warmth, and quiet authority."),
        PlayerRank(10, "The Future You", 3300, 5000, "Grandmaster Orator — All Insights & Badges Unlocked", "You speak with unshakeable confidence, clarity, and authenticity.")
    )

    val taskBadgeIds: Map<PlayTaskType, String> = mapOf(
        PlayTaskType.ARTICULATION to "badge-task-articulation",
        PlayTaskType.CLARITY to "badge-task-clarity",
        PlayTaskType.CONVERSATION to "badge-task-conversation",
        PlayTaskType.EYE_CONTACT to "badge-task-eye-contact",
        PlayTaskType.VOICE to "badge-task-voice",
        PlayTaskType.STRUCTURE to "badge-task-structure",
        PlayTaskType.LISTENING to "badge-task-listening",
        PlayTaskType.HABITS to "badge-task-habits",
        PlayTaskType.STORYTELLING to "badge-task-storytelling",
        PlayTaskType.HUMOR to "badge-task-humor",
        PlayTaskType.COMPOSURE to "badge-task-composure",
        PlayTaskType.PRESSURE to "badge-task-pressure"
    )

    val allBadges: List<GamificationBadge> = listOf(
        GamificationBadge("badge-calm-starter", "Calm Starter", "Level", "Common", "Mastered the calm reset on Level 1.", "Clear Level 1 with 60+ score"),
        GamificationBadge("badge-confidence-spark", "Confidence Spark", "Level", "Common", "Built your confidence mindset on Level 2.", "Clear Level 2 with 55+ score"),
        GamificationBadge("badge-twister-tongue", "Twister Tongue", "Level", "Common", "Warmed up your articulation on Level 3.", "Clear Level 3 with 58+ score"),
        GamificationBadge("badge-seven-c", "Seven-C Master", "Level", "Common", "Hit the 7 Cs of communication on Level 4.", "Clear Level 4 with 60+ score"),
        GamificationBadge("badge-conversation-opener", "Conversation Opener", "Level", "Rare", "Opened a real conversation on Level 5.", "Clear Level 5 with 55+ score"),
        GamificationBadge("badge-presence-pro", "Presence Pro", "Level", "Rare", "Held calm eye contact and strong body language on Level 6.", "Clear Level 6 with 58+ score"),
        GamificationBadge("badge-voice-artist", "Voice Artist", "Level", "Rare", "Played with pitch, pace and pause on Level 7.", "Clear Level 7 with 61+ score"),
        GamificationBadge("badge-prep-master", "PREP Master", "Level", "Epic", "Structured a tight PREP answer on Level 8.", "Clear Level 8 with 64+ score"),
        GamificationBadge("badge-active-listener", "Active Listener", "Level", "Epic", "Listened, echoed and empathized on Level 9.", "Clear Level 9 with 67+ score"),
        GamificationBadge("badge-habit-breaker", "Habit Breaker", "Level", "Epic", "Dropped a habit and replaced it with a power move on Level 10.", "Clear Level 10 with 70+ score"),
        GamificationBadge("badge-clean-speaker", "Clean Speaker", "Level", "Epic", "Replaced fillers with power pauses on Level 11.", "Clear Level 11 with 72+ score"),
        GamificationBadge("badge-pace-master", "Pace Master", "Level", "Epic", "Found a steady, confident pace on Level 12.", "Clear Level 12 with 73+ score"),
        GamificationBadge("badge-car-storyteller", "CAR Storyteller", "Level", "Epic", "Told a clear Conflict-Action-Result story on Level 13.", "Clear Level 13 with 75+ score"),
        GamificationBadge("badge-warm-wit", "Warm Wit", "Level", "Epic", "Landed a light, relatable funny line on Level 14.", "Clear Level 14 with 76+ score"),
        GamificationBadge("badge-conflict-cool", "Conflict Cool", "Level", "Legendary", "Stayed calm and held a boundary in conflict on Level 15.", "Clear Level 15 with 80+ score"),
        GamificationBadge("badge-pressure-thinker", "Pressure Thinker", "Level", "Legendary", "Thought fast and stayed clear under pressure on Level 16.", "Clear Level 16 with 82+ score"),
        GamificationBadge("badge-pitch-pro", "Pitch Pro", "Level", "Legendary", "Delivered a sharp elevator pitch on Level 17.", "Clear Level 17 with 84+ score"),
        GamificationBadge("badge-future-you", "Future You", "Level", "Legendary", "Brought it all together and won the final boss on Level 18.", "Clear Level 18 with 86+ score"),

        GamificationBadge("badge-task-articulation", "Crisp Speaker", "Task", "Common", "Completed an articulation warm-up bot task.", "Complete an articulation bot task"),
        GamificationBadge("badge-task-clarity", "Clear & Concise", "Task", "Common", "Completed a clarity-focused bot task.", "Complete a clarity bot task"),
        GamificationBadge("badge-task-conversation", "Ice Breaker", "Task", "Rare", "Completed a conversation-starter bot task.", "Complete a conversation bot task"),
        GamificationBadge("badge-task-eye-contact", "Lock In", "Task", "Rare", "Held steady presence through an eye-contact/body-language task.", "Complete an eye contact bot task"),
        GamificationBadge("badge-task-voice", "Voice Player", "Task", "Rare", "Completed a voice bot task.", "Complete a voice bot task"),
        GamificationBadge("badge-task-structure", "Structured Mind", "Task", "Rare", "Completed a structure-focused bot task.", "Complete a structure bot task"),
        GamificationBadge("badge-task-listening", "Deep Listener", "Task", "Epic", "Completed a listening bot task.", "Complete a listening bot task"),
        GamificationBadge("badge-task-habits", "Habit Keeper", "Task", "Epic", "Completed a habit-breaking bot task.", "Complete a habits bot task"),
        GamificationBadge("badge-task-storytelling", "Storyteller", "Task", "Epic", "Completed a storytelling bot task.", "Complete a storytelling bot task"),
        GamificationBadge("badge-task-humor", "Comic Timing", "Task", "Epic", "Completed a humor bot task.", "Complete a humor bot task"),
        GamificationBadge("badge-task-composure", "Composure Elite", "Task", "Epic", "Completed a composure-focused bot task.", "Complete a composure bot task"),
        GamificationBadge("badge-task-pressure", "Pressure Player", "Task", "Legendary", "Completed a pressure bot task and kept one solid point.", "Complete a pressure bot task"),

        GamificationBadge("badge-streak-3", "3-Day Fire", "Streak", "Common", "Maintained a 3-day reflection speaking streak.", "Record 3 days in a row"),
        GamificationBadge("badge-streak-7", "Weekly Warrior", "Streak", "Rare", "Kept the momentum alive for a full week.", "Record 7 days in a row"),
        GamificationBadge("badge-zero-fillers", "Zero Filler Ninja", "Skill", "Epic", "Delivered a session with virtually zero filler words.", "Achieve 95+ score on speech clarity"),
        GamificationBadge("badge-streak-30", "Unstoppable", "Streak", "Legendary", "A full month of showing up for yourself.", "Record 30 days in a row"),
        GamificationBadge("badge-quest-complete", "The Future You", "Milestone", "Legendary", "Cleared every level of the 18-level quest and became the speaker you imagined.", "Clear all 18 practice levels")
    )

    fun findById(id: String): PlayLevel? = allLevels.firstOrNull { it.id == id }

    fun findByNumber(number: Int): PlayLevel? = allLevels.firstOrNull { it.level == number }
}
