package com.yash.futureyou.data.learn

/**
 * Exact port of frontend/src/data/flashLessons.ts paired with playLevelId mappings
 * from frontend/src/data/learnLessons.ts. All lesson text is preserved verbatim.
 */
object FlashLessonsData {
    val allLessons: List<FlashLesson> = listOf(
        // Lesson 1 (Easy)
        FlashLesson(
            id = "tongue-twisters",
            title = "Tongue Twisters",
            level = LessonLevel.EASY,
            minutes = 3,
            playLevelId = "level-1",
            playLevelNumber = 3,
            cards = listOf(
                LessonCard.Hook("Your first sentence sounds mumbled, and the rest of the talk never recovers."),
                LessonCard.Concept("Warm up your tongue before you speak, just like you stretch before a run."),
                LessonCard.Flip(
                    question = "How many times do you repeat each twister?",
                    answer = "5 times. Start slow, then get faster."
                ),
                LessonCard.SayThis(
                    dont = "Walk into a presentation cold.",
                    say = "Say \"Unique New York\" 5 times first."
                ),
                LessonCard.Quiz(
                    question = "Why do tongue twisters help?",
                    options = listOf(
                        "They make your voice louder.",
                        "They activate the muscles of your tongue.",
                        "They teach grammar."
                    ),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Say \"Red lorry, yellow lorry\" 5 times, getting faster without slipping."),
                LessonCard.Recap("Warm up, then speak. Twisters: Unique New York, Red lorry yellow lorry, I scream you scream we all scream for ice cream.")
            )
        ),
        // Lesson 2 (Easy)
        FlashLesson(
            id = "seven-cs",
            title = "The 7 Cs of Communication",
            level = LessonLevel.EASY,
            minutes = 3,
            playLevelId = "level-2",
            playLevelNumber = 4,
            cards = listOf(
                LessonCard.Hook("You explained everything, and the listener is still confused."),
                LessonCard.Concept("Completeness, Conciseness, Consideration, Clarity, Concreteness, Courtesy, Correctness. Check your message against all 7."),
                LessonCard.Flip(
                    question = "Which C means giving facts and examples instead of vague words?",
                    answer = "Concreteness."
                ),
                LessonCard.SayThis(
                    dont = "\"Send it sometime.\"",
                    say = "\"Please send the report by 5 pm today. Thank you.\""
                ),
                LessonCard.Quiz(
                    question = "Which C is missing in \"Give me the notes now\"?",
                    options = listOf("Courtesy.", "Correctness.", "Concreteness."),
                    answerIndex = 0
                ),
                LessonCard.TryIt("Take a message you wrote today and find one C you can improve."),
                LessonCard.Recap("The 7 Cs are your checklist before you speak or write.")
            )
        ),
        // Lesson 3 (Easy)
        FlashLesson(
            id = "starting-a-conversation",
            title = "Starting a Conversation",
            level = LessonLevel.EASY,
            minutes = 3,
            playLevelId = "level-3",
            playLevelNumber = 5,
            cards = listOf(
                LessonCard.Hook("You said \"hi\", and then you had nothing to say."),
                LessonCard.Concept("Skip the boring small talk. Find something you both share, then build on it."),
                LessonCard.Flip(
                    question = "What is a \"me-too\"?",
                    answer = "Something you and the other person both have in common, like the same class or hobby."
                ),
                LessonCard.SayThis(
                    dont = "\"Nice shirt.\"",
                    say = "\"You have a really warm smile. It made me feel comfortable.\""
                ),
                LessonCard.Quiz(
                    question = "Which is the best opener?",
                    options = listOf(
                        "\"What are your marks?\"",
                        "\"This room is so cold, how do you stay focused here?\"",
                        "\"What is your salary?\""
                    ),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Start a chat with one new person today. Find one me-too and give one unique compliment."),
                LessonCard.Recap("Me-too, unique compliment, ask an opinion, and be present with eye contact.")
            )
        ),
        // Lesson 4 (Medium)
        FlashLesson(
            id = "eye-contact-body-language",
            legacyLearnId = "posture-and-body-language",
            title = "Eye Contact and Body Language",
            level = LessonLevel.MEDIUM,
            minutes = 3,
            playLevelId = "level-4",
            playLevelNumber = 6,
            cards = listOf(
                LessonCard.Hook("Your words say confident, but your body says nervous."),
                LessonCard.Concept("Body language shows what people really feel, and helps you understand what they want to say."),
                LessonCard.Flip(
                    question = "Where do your eyes go when you speak to a group?",
                    answer = "Right, left, and center, so everyone feels included."
                ),
                LessonCard.Flip(
                    question = "Why does eye contact matter?",
                    answer = "It builds trust. People believe you more when you look at them."
                ),
                LessonCard.Flip(
                    question = "What are common slouch mistakes?",
                    answer = "Rounded shoulders, head pushed forward, and leaning on the desk. Fix it: spine straight, shoulders down."
                ),
                LessonCard.SayThis(
                    dont = "Look at the floor, hide your hands, fidget.",
                    say = "Spine straight, hands visible, face relaxed."
                ),
                LessonCard.Quiz(
                    question = "Which one is a power posture?",
                    options = listOf(
                        "Slouching with hands in pockets.",
                        "Spine straight, hands moving and visible.",
                        "Arms crossed tightly."
                    ),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Record a 30-second video of yourself speaking. Check your spine, hands, face and eyes."),
                LessonCard.Recap("Spine, hands, face, eyes.")
            )
        ),
        // Lesson 5 (Medium)
        FlashLesson(
            id = "voice-3p",
            legacyLearnId = "voice-energy-and-volume",
            title = "Voice 3P: Pitch, Pace, Pause",
            level = LessonLevel.MEDIUM,
            minutes = 3,
            playLevelId = "level-5",
            playLevelNumber = 7,
            cards = listOf(
                LessonCard.Hook("Same words, different voice, completely different result."),
                LessonCard.Concept("3P = Pitch (high or low), Pace (speed), Pause (silence)."),
                LessonCard.Flip(
                    question = "What does Pitch mean?",
                    answer = "How high or low your voice sounds."
                ),
                LessonCard.Flip(
                    question = "How do you add energy to your voice?",
                    answer = "Use more volume on key words and smile while you speak. People can hear a smile in your voice."
                ),
                LessonCard.SayThis(
                    dont = "Speak in one flat tone at full speed.",
                    say = "Change your pitch, slow down on key words, and pause after them."
                ),
                LessonCard.Quiz(
                    question = "What does a pause do?",
                    options = listOf(
                        "Wastes time.",
                        "Lets your key point sink in.",
                        "Shows you forgot."
                    ),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Read a paragraph aloud, record it, and check your 3P."),
                LessonCard.Recap("Pitch, Pace, Pause. Record yourself and fix one P at a time.")
            )
        ),
        // Lesson 6 (Medium)
        FlashLesson(
            id = "prep-structure",
            legacyLearnId = "structuring-your-thoughts",
            title = "PREP: Structure Your Answer",
            level = LessonLevel.MEDIUM,
            minutes = 3,
            playLevelId = "level-6",
            playLevelNumber = 8,
            cards = listOf(
                LessonCard.Hook("Your answer was good, but nobody followed it."),
                LessonCard.Concept("PREP = Point, Reason, Example."),
                LessonCard.Flip(
                    question = "What comes first in PREP?",
                    answer = "Your main point, before any explanation."
                ),
                LessonCard.SayThis(
                    dont = "Explain for two minutes before the point.",
                    say = "\"I'd choose React. It's faster to build UI, like Compose. For example, my first project used it.\""
                ),
                LessonCard.Quiz(
                    question = "What comes right after the Point?",
                    options = listOf("Example.", "Reason.", "Thank you."),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Answer \"Why this course?\" in 3 sentences using PREP."),
                LessonCard.Recap("Point, Reason, Example. Start strong, end strong, don't over-explain.")
            )
        ),
        // Lesson 7 (Medium)
        FlashLesson(
            id = "listen-like-a-pro",
            title = "Listen Like a Pro",
            level = LessonLevel.MEDIUM,
            minutes = 3,
            playLevelId = "level-7",
            playLevelNumber = 9,
            cards = listOf(
                LessonCard.Hook("You were waiting for your turn to talk, not listening."),
                LessonCard.Concept("Listen to the feeling behind the words (empathy). Use their name, echo them, and see things from their level."),
                LessonCard.Flip(
                    question = "What is echoing?",
                    answer = "Repeat their last word or phrase, then add your own thought."
                ),
                LessonCard.SayThis(
                    dont = "\"Okay, but listen to me.\"",
                    say = "Them: \"I'm so stressed about exams.\" You: \"Stressed about exams... which subject worries you most?\""
                ),
                LessonCard.Quiz(
                    question = "What is the sweetest sound to anyone?",
                    options = listOf("Their own name.", "Your opinion.", "A long story."),
                    answerIndex = 0
                ),
                LessonCard.TryIt("In your next chat, echo one phrase and use their name once."),
                LessonCard.Recap("Empathy, name, echo, level down.")
            )
        ),
        // Lesson 8 (Medium)
        FlashLesson(
            id = "five-habits-to-stop",
            legacyLearnId = "habits-to-stop",
            title = "Five Habits to Stop",
            level = LessonLevel.MEDIUM,
            minutes = 3,
            playLevelId = "level-8",
            playLevelNumber = 10,
            cards = listOf(
                LessonCard.Hook("Five small habits are making you look less confident."),
                LessonCard.Concept("Stop over-explaining, fidgeting, asking permission, avoiding hard conversations, and being inconsistent."),
                LessonCard.Flip(
                    question = "What do you do instead of asking permission?",
                    answer = "State what you want with confidence."
                ),
                LessonCard.SayThis(
                    dont = "\"Is it okay if I maybe say something?\"",
                    say = "\"I'd like to share an idea.\""
                ),
                LessonCard.Quiz(
                    question = "Which one is over-explaining?",
                    options = listOf(
                        "A one-line answer.",
                        "Five minutes of backstory for a yes or no question.",
                        "A short example."
                    ),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Pick one of the 5 habits and avoid it for a whole day."),
                LessonCard.Recap("Fix one habit a week.")
            )
        ),
        // Lesson 9 (Hard)
        FlashLesson(
            id = "storytelling-car",
            legacyLearnId = "storytelling-with-car",
            title = "Storytelling with CAR",
            level = LessonLevel.HARD,
            minutes = 3,
            playLevelId = "level-9",
            playLevelNumber = 13,
            cards = listOf(
                LessonCard.Hook("Your story was long, and nobody remembers the point."),
                LessonCard.Concept("CAR = Conflict, Action, Result."),
                LessonCard.Flip(
                    question = "What does a good story start with?",
                    answer = "The conflict, the problem you faced."
                ),
                LessonCard.Flip(
                    question = "What is STAR?",
                    answer = "The interview version of CAR: Situation, Task, Action, Result."
                ),
                LessonCard.SayThis(
                    dont = "Start with 5 minutes of background.",
                    say = "\"Our app crashed before the demo. I debugged it all night. It ran perfectly the next morning.\""
                ),
                LessonCard.Quiz(
                    question = "Which line is the Result?",
                    options = listOf(
                        "\"The app crashed.\"",
                        "\"I fixed the bug.\"",
                        "\"The demo went smoothly.\""
                    ),
                    answerIndex = 2
                ),
                LessonCard.TryIt("Tell a 30-second CAR story from one of your own projects."),
                LessonCard.Recap("Conflict, Action, Result. One of each, keep it short.")
            )
        ),
        // Lesson 10 (Hard)
        FlashLesson(
            id = "using-humor",
            legacyLearnId = "tone-and-expression",
            title = "Using Humor",
            level = LessonLevel.HARD,
            minutes = 3,
            playLevelId = "level-10",
            playLevelNumber = 14,
            cards = listOf(
                LessonCard.Hook("Everyone respected the serious speaker, but remembered the funny one."),
                LessonCard.Concept("In a normal conversation, switch to a light, funny moment at the right time."),
                LessonCard.Flip(
                    question = "What should humor never do?",
                    answer = "Make fun of the other person."
                ),
                LessonCard.SayThis(
                    dont = "Joke at someone's expense.",
                    say = "\"I debugged for 3 hours and found a missing semicolon. We're best friends now.\""
                ),
                LessonCard.Quiz(
                    question = "When should you hold back humor?",
                    options = listOf(
                        "When the mood is serious.",
                        "When everyone is smiling.",
                        "While telling a story."
                    ),
                    answerIndex = 0
                ),
                LessonCard.TryIt("Add one funny line to a story you already tell."),
                LessonCard.Recap("Read the room, keep it light, joke about yourself.")
            )
        ),
        // Lesson 11 (Hard)
        FlashLesson(
            id = "staying-calm-in-conflict",
            title = "Staying Calm in Conflict",
            level = LessonLevel.HARD,
            minutes = 3,
            playLevelId = "level-11",
            playLevelNumber = 15,
            cards = listOf(
                LessonCard.Hook("Someone said something rude, and you replied before thinking."),
                LessonCard.Concept("No react, give respond. 4P = Pause, Process, Plan, Proceed."),
                LessonCard.Flip(
                    question = "What is the broken record technique?",
                    answer = "Calmly repeat the thing you are serious about, instead of using bad words."
                ),
                LessonCard.SayThis(
                    dont = "\"You always do this!\"",
                    say = "\"I need the work done by Friday.\" Repeat it calmly if needed."
                ),
                LessonCard.Quiz(
                    question = "What is the first step of 4P?",
                    options = listOf("Proceed.", "Pause.", "Plan."),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Next time you feel annoyed, take one breath before you reply."),
                LessonCard.Recap("Pause, Process, Plan, Proceed. No react, give respond.")
            )
        ),
        // Lesson 12 (Hard)
        FlashLesson(
            id = "thinking-fast-under-pressure",
            title = "Thinking Fast Under Pressure",
            level = LessonLevel.HARD,
            minutes = 3,
            playLevelId = "level-12",
            playLevelNumber = 16,
            cards = listOf(
                LessonCard.Hook("Someone asks a surprise question, and your mind goes blank."),
                LessonCard.Concept("Take a 3-second clarity pause. Then use the 3-2-1 rule: 3 steps, 2 types, 1 thing."),
                LessonCard.Flip(
                    question = "What do you do in the first 3 seconds?",
                    answer = "Pause, and find one solid point."
                ),
                LessonCard.Flip(
                    question = "How do you handle a curveball question?",
                    answer = "Pause, breathe, then answer in 3 points."
                ),
                LessonCard.SayThis(
                    dont = "\"Uhh, umm, I don't know...\"",
                    say = "(pause) \"There are 2 types. First...\""
                ),
                LessonCard.Quiz(
                    question = "What is the best daily practice?",
                    options = listOf(
                        "Speak for 2 minutes on a random topic.",
                        "Read silently.",
                        "Avoid questions."
                    ),
                    answerIndex = 0
                ),
                LessonCard.TryIt("Pick a random topic (chai, rain, your phone) and speak on it for 2 minutes."),
                LessonCard.Recap("3-second pause, then 3-2-1. Practice 2 minutes daily.")
            )
        ),
        // Lesson 13 (Easy)
        FlashLesson(
            id = "calm-and-grounded",
            title = "Calm and Grounded",
            level = LessonLevel.EASY,
            minutes = 3,
            playLevelId = "level-calm-grounded",
            playLevelNumber = 1,
            cards = listOf(
                LessonCard.Hook("Your heart is racing, your hands are shaking, and you have to speak in one minute."),
                LessonCard.Concept("Slow breathing tells your body it is safe. Relax your shoulders, pause, then start."),
                LessonCard.Flip(
                    question = "How should you breathe to calm your nerves?",
                    answer = "Breathe in slowly through your nose, then breathe out even more slowly."
                ),
                LessonCard.SayThis(
                    dont = "Rush into your first sentence with your shoulders up near your ears.",
                    say = "Breathe out, drop your shoulders, pause for one second, then begin."
                ),
                LessonCard.Quiz(
                    question = "What does slow breathing do?",
                    options = listOf(
                        "It tells your body you are safe and calms your nerves.",
                        "It makes you speak faster.",
                        "It hides your voice."
                    ),
                    answerIndex = 0
                ),
                LessonCard.TryIt("Take 3 slow breaths, drop your shoulders, sit or stand tall, then say your name out loud."),
                LessonCard.Recap("Breathe, drop your shoulders, pause, reset your posture.")
            )
        ),
        // Lesson 14 (Easy)
        FlashLesson(
            id = "build-your-confidence",
            title = "Build Your Confidence",
            level = LessonLevel.EASY,
            minutes = 3,
            playLevelId = "level-build-confidence",
            playLevelNumber = 2,
            cards = listOf(
                LessonCard.Hook("You know your topic well, but you still do not feel confident."),
                LessonCard.Concept("Confidence is built, not born. It grows from doing, seeing others like you succeed, honest feedback, calm nerves and reflection."),
                LessonCard.Flip(
                    question = "What are the 5 sources of confidence?",
                    answer = "Mastery experience, seeing others like you succeed, specific honest feedback, managing nerves, and reflection."
                ),
                LessonCard.SayThis(
                    dont = "\"I am bad at speaking. I will mess up.\"",
                    say = "\"I have prepared. I can do this, and I get better every time.\""
                ),
                LessonCard.Quiz(
                    question = "Which one is a mastery experience?",
                    options = listOf(
                        "Watching a video about speaking.",
                        "Giving a short talk and getting through it.",
                        "Hoping you feel brave."
                    ),
                    answerIndex = 1
                ),
                LessonCard.TryIt("Make eye contact with one person, use your hands, and say 3 good things about yourself out loud. Then picture yourself as an expert."),
                LessonCard.Recap("Eye contact, hands, positive self-talk, picture yourself as an expert. Confidence grows from doing.")
            )
        ),
        // Lesson 15 (Medium)
        FlashLesson(
            id = "clean-speech",
            title = "Clean Speech",
            level = LessonLevel.MEDIUM,
            minutes = 3,
            playLevelId = "level-clean-speech",
            playLevelNumber = 11,
            cards = listOf(
                LessonCard.Hook("You said \"um\" and \"like\" so many times that your message got lost."),
                LessonCard.Concept("Fillers show up when your brain needs time to think. Give it that time with a silent pause."),
                LessonCard.Flip(
                    question = "Why do filler words happen?",
                    answer = "Your mind is searching for the next word, and silence feels scary."
                ),
                LessonCard.SayThis(
                    dont = "\"So, um, like, you know, we should...\"",
                    say = "\"We should... (pause) start now.\""
                ),
                LessonCard.Quiz(
                    question = "What should you do instead of saying a filler?",
                    options = listOf("Speak faster.", "Say another filler.", "Pause silently."),
                    answerIndex = 2
                ),
                LessonCard.TryIt("Speak for 30 seconds about your day. Every time you want to say a filler, pause instead."),
                LessonCard.Recap("Think, pause, speak. Silence sounds confident.")
            )
        ),
        // Lesson 16 (Medium)
        FlashLesson(
            id = "steady-pace",
            title = "Steady Pace",
            level = LessonLevel.MEDIUM,
            minutes = 3,
            playLevelId = "level-steady-pace",
            playLevelNumber = 12,
            cards = listOf(
                LessonCard.Hook("You spoke so fast that nobody could keep up, or so slow that they lost interest."),
                LessonCard.Concept("A good speaking speed is about 130 to 170 words per minute. Slow down and pause on key points."),
                LessonCard.Flip(
                    question = "What is the ideal speaking pace?",
                    answer = "130 to 170 words per minute."
                ),
                LessonCard.SayThis(
                    dont = "Rush through every sentence at the same speed.",
                    say = "Keep a steady pace, then slow down and pause on your key point."
                ),
                LessonCard.Quiz(
                    question = "Which speed is in the good zone?",
                    options = listOf(
                        "About 150 words per minute.",
                        "About 250 words per minute.",
                        "About 60 words per minute."
                    ),
                    answerIndex = 0
                ),
                LessonCard.TryIt("Read one paragraph aloud for 1 minute. Count the words and check if you are between 130 and 170."),
                LessonCard.Recap("130 to 170 words per minute. Pause on key points.")
            )
        ),
        // Lesson 17 (Hard)
        FlashLesson(
            id = "pitch-command",
            title = "Pitch Command",
            level = LessonLevel.HARD,
            minutes = 3,
            playLevelId = "level-pitch-command",
            playLevelNumber = 17,
            cards = listOf(
                LessonCard.Hook("You get 30 seconds with someone important, and you ramble."),
                LessonCard.Concept("An elevator pitch has 4 parts: Who you are, What you do, Why it matters, and your Ask."),
                LessonCard.Flip(
                    question = "What is the last part of an elevator pitch?",
                    answer = "The ask: what you want the listener to do next."
                ),
                LessonCard.SayThis(
                    dont = "\"Um, I do many things, so, yeah...\"",
                    say = "\"I'm Anjali, a developer. I build learning apps that help students speak with confidence. Can I show you a demo?\""
                ),
                LessonCard.Quiz(
                    question = "What does the Ask mean in a pitch?",
                    options = listOf(
                        "Your life story.",
                        "Questions the listener asks you.",
                        "What you want them to do next."
                    ),
                    answerIndex = 2
                ),
                LessonCard.TryIt("Write your 4-part pitch and say it out loud in 30 seconds."),
                LessonCard.Recap("Who, What, Why, Ask. Keep it under 30 seconds.")
            )
        ),
        // Lesson 18 (Hard)
        FlashLesson(
            id = "full-command",
            title = "Full Command",
            level = LessonLevel.HARD,
            minutes = 3,
            playLevelId = "level-full-command",
            playLevelNumber = 18,
            cards = listOf(
                LessonCard.Hook("You knew the answers, but the interview still felt shaky."),
                LessonCard.Concept("A strong interview has 3 things: a great first impression, a clear structure, and a strong close."),
                LessonCard.Flip(
                    question = "What are the 3 parts of a strong interview?",
                    answer = "First impression, structure, strong close."
                ),
                LessonCard.SayThis(
                    dont = "Mumble your hello, ramble, and end with \"That's all, I guess.\"",
                    say = "Smile and greet clearly, answer with PREP, and end with \"Thank you. I'm excited about this role.\""
                ),
                LessonCard.Quiz(
                    question = "Which one is a strong close?",
                    options = listOf(
                        "\"Thank you. I'm excited to contribute to this team.\"",
                        "\"I think that's it, sorry.\"",
                        "Silence and looking away."
                    ),
                    answerIndex = 0
                ),
                LessonCard.TryIt("Do a 1-minute mock interview: greet, answer one question with PREP, then close."),
                LessonCard.Recap("First impression, structure, strong close.")
            )
        )
    )

    val orderedByLadder: List<FlashLesson> = allLessons.sortedBy { it.playLevelNumber }

    fun findById(id: String): FlashLesson? =
        allLessons.firstOrNull { it.id == id || it.legacyLearnId == id }

    fun canonicalId(rawId: String): String =
        findById(rawId)?.id ?: rawId

    fun byLevel(level: LessonLevel): List<FlashLesson> =
        orderedByLadder.filter { it.level == level }
}
