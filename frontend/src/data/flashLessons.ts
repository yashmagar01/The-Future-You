import type { FlashLesson } from "./learnTypes"; // import our lesson type

export const flashLessons: FlashLesson[] = [ // the list of all 18 flashcard lessons
  { // Lesson 1
    id: "tongue-twisters", // slug id
    title: "Tongue Twisters", // lesson name
    level: "easy", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Your first sentence sounds mumbled, and the rest of the talk never recovers." }, // card 1
      { kind: "concept", text: "Warm up your tongue before you speak, just like you stretch before a run." }, // card 2
      { kind: "flip", question: "How many times do you repeat each twister?", answer: "5 times. Start slow, then get faster." }, // card 3
      { kind: "saythis", dont: "Walk into a presentation cold.", say: "Say \"Unique New York\" 5 times first." }, // card 4
      { kind: "quiz", question: "Why do tongue twisters help?", options: ["They make your voice louder.", "They activate the muscles of your tongue.", "They teach grammar."], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Say \"Red lorry, yellow lorry\" 5 times, getting faster without slipping." }, // card 6
      { kind: "recap", text: "Warm up, then speak. Twisters: Unique New York, Red lorry yellow lorry, I scream you scream we all scream for ice cream." }, // card 7
    ], // end of cards
  }, // end of lesson 1
  { // Lesson 2
    id: "seven-cs", // slug id
    title: "The 7 Cs of Communication", // lesson name
    level: "easy", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You explained everything, and the listener is still confused." }, // card 1
      { kind: "concept", text: "Completeness, Conciseness, Consideration, Clarity, Concreteness, Courtesy, Correctness. Check your message against all 7." }, // card 2
      { kind: "flip", question: "Which C means giving facts and examples instead of vague words?", answer: "Concreteness." }, // card 3
      { kind: "saythis", dont: "\"Send it sometime.\"", say: "\"Please send the report by 5 pm today. Thank you.\"" }, // card 4
      { kind: "quiz", question: "Which C is missing in \"Give me the notes now\"?", options: ["Courtesy.", "Correctness.", "Concreteness."], answerIndex: 0 }, // card 5 (A = 0)
      { kind: "tryit", task: "Take a message you wrote today and find one C you can improve." }, // card 6
      { kind: "recap", text: "The 7 Cs are your checklist before you speak or write." }, // card 7
    ], // end of cards
  }, // end of lesson 2
  { // Lesson 3
    id: "starting-a-conversation", // slug id
    title: "Starting a Conversation", // lesson name
    level: "easy", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You said \"hi\", and then you had nothing to say." }, // card 1
      { kind: "concept", text: "Skip the boring small talk. Find something you both share, then build on it." }, // card 2
      { kind: "flip", question: "What is a \"me-too\"?", answer: "Something you and the other person both have in common, like the same class or hobby." }, // card 3
      { kind: "saythis", dont: "\"Nice shirt.\"", say: "\"You have a really warm smile. It made me feel comfortable.\"" }, // card 4
      { kind: "quiz", question: "Which is the best opener?", options: ["\"What are your marks?\"", "\"This room is so cold, how do you stay focused here?\"", "\"What is your salary?\""], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Start a chat with one new person today. Find one me-too and give one unique compliment." }, // card 6
      { kind: "recap", text: "Me-too, unique compliment, ask an opinion, and be present with eye contact." }, // card 7
    ], // end of cards
  }, // end of lesson 3
  { // Lesson 4
    id: "eye-contact-body-language", // slug id
    title: "Eye Contact and Body Language", // lesson name
    level: "medium", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Your words say confident, but your body says nervous." }, // card 1
      { kind: "concept", text: "Body language shows what people really feel, and helps you understand what they want to say." }, // card 2
      { kind: "flip", question: "Where do your eyes go when you speak to a group?", answer: "Right, left, and center, so everyone feels included." }, // card 3
      { kind: "flip", question: "Why does eye contact matter?", answer: "It builds trust. People believe you more when you look at them." }, // extra card
      { kind: "flip", question: "What are common slouch mistakes?", answer: "Rounded shoulders, head pushed forward, and leaning on the desk. Fix it: spine straight, shoulders down." }, // extra card
      { kind: "saythis", mode: "do", dont: "Look at the floor, hide your hands, fidget.", say: "Spine straight, hands visible, face relaxed." }, // card 4 (physical action)
      { kind: "quiz", question: "Which one is a power posture?", options: ["Slouching with hands in pockets.", "Spine straight, hands moving and visible.", "Arms crossed tightly."], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Record a 30-second video of yourself speaking. Check your spine, hands, face and eyes." }, // card 6
      { kind: "recap", text: "Spine, hands, face, eyes." }, // card 7
    ], // end of cards
  }, // end of lesson 4
  { // Lesson 5
    id: "voice-3p", // slug id
    title: "Voice 3P: Pitch, Pace, Pause", // lesson name
    level: "medium", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Same words, different voice, completely different result." }, // card 1
      { kind: "concept", text: "3P = Pitch (high or low), Pace (speed), Pause (silence)." }, // card 2
      { // voice demo card right after the concept card
        kind: "voicedemo", // voice demo card type
        title: "Hear the 3 Ps in action", // short title for the demo
        examples: [ // wrong vs right voice examples
          { label: "wrong", text: "{um} so like, I don't know what you are doing, {uh} but, like, we should just, you know, start", rate: 1.6, pitch: 1.2, tip: "Too fast, no pauses, filler words (um, uh, like)" }, // wrong example
          { label: "right", text: "I know what you are doing. | Let's start with the plan. | First, the budget.", rate: 0.9, pitch: 1.0, tip: "Slow pace, clear pauses, steady pitch" }, // right example
        ], // end of examples
      }, // end of voicedemo card
      { kind: "flip", question: "What does Pitch mean?", answer: "How high or low your voice sounds." }, // card 3
      { kind: "flip", question: "How do you add energy to your voice?", answer: "Use more volume on key words and smile while you speak. People can hear a smile in your voice." }, // extra card
      { kind: "saythis", dont: "Speak in one flat tone at full speed.", say: "Change your pitch, slow down on key words, and pause after them." }, // card 4
      { kind: "quiz", question: "What does a pause do?", options: ["Wastes time.", "Lets your key point sink in.", "Shows you forgot."], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Read a paragraph aloud, record it, and check your 3P." }, // card 6
      { kind: "recap", text: "Pitch, Pace, Pause. Record yourself and fix one P at a time." }, // card 7
    ], // end of cards
  }, // end of lesson 5
  { // Lesson 6
    id: "prep-structure", // slug id
    title: "PREP: Structure Your Answer", // lesson name
    level: "medium", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Your answer was good, but nobody followed it." }, // card 1
      { kind: "concept", text: "PREP = Point, Reason, Example." }, // card 2
      { kind: "flip", question: "What comes first in PREP?", answer: "Your main point, before any explanation." }, // card 3
      { kind: "saythis", dont: "Explain for two minutes before the point.", say: "\"I'd choose React. It's faster to build UI, like Compose. For example, my first project used it.\"" }, // card 4
      { kind: "quiz", question: "What comes right after the Point?", options: ["Example.", "Reason.", "Thank you."], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Answer \"Why this course?\" in 3 sentences using PREP." }, // card 6
      { kind: "recap", text: "Point, Reason, Example. Start strong, end strong, don't over-explain." }, // card 7
    ], // end of cards
  }, // end of lesson 6
  { // Lesson 7
    id: "listen-like-a-pro", // slug id
    title: "Listen Like a Pro", // lesson name
    level: "medium", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You were waiting for your turn to talk, not listening." }, // card 1
      { kind: "concept", text: "Listen to the feeling behind the words (empathy). Use their name, echo them, and see things from their level." }, // card 2
      { kind: "flip", question: "What is echoing?", answer: "Repeat their last word or phrase, then add your own thought." }, // card 3
      { kind: "saythis", dont: "\"Okay, but listen to me.\"", say: "Them: \"I'm so stressed about exams.\" You: \"Stressed about exams... which subject worries you most?\"" }, // card 4
      { kind: "quiz", question: "What is the sweetest sound to anyone?", options: ["Their own name.", "Your opinion.", "A long story."], answerIndex: 0 }, // card 5 (A = 0)
      { kind: "tryit", task: "In your next chat, echo one phrase and use their name once." }, // card 6
      { kind: "recap", text: "Empathy, name, echo, level down." }, // card 7
    ], // end of cards
  }, // end of lesson 7
  { // Lesson 8
    id: "five-habits-to-stop", // slug id
    title: "Five Habits to Stop", // lesson name
    level: "medium", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Five small habits are making you look less confident." }, // card 1
      { kind: "concept", text: "Stop over-explaining, fidgeting, asking permission, avoiding hard conversations, and being inconsistent." }, // card 2
      { // voice demo card right after the concept card
        kind: "voicedemo", // voice demo card type
        title: "Hear the difference", // short title for the demo
        examples: [ // wrong vs right voice examples
          { label: "wrong", text: "Is it okay if I maybe say something? Sorry, if that's alright?", rate: 1.1, pitch: 1.3, tip: "Asking permission sounds unsure" }, // wrong example
          { label: "right", text: "I'd like to share an idea.", rate: 0.9, pitch: 0.95, tip: "Say it plainly and with confidence" }, // right example
        ], // end of examples
      }, // end of voicedemo card
      { kind: "flip", question: "What do you do instead of asking permission?", answer: "State what you want with confidence." }, // card 3
      { kind: "saythis", dont: "\"Is it okay if I maybe say something?\"", say: "\"I'd like to share an idea.\"" }, // card 4
      { kind: "quiz", question: "Which one is over-explaining?", options: ["A one-line answer.", "Five minutes of backstory for a yes or no question.", "A short example."], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Pick one of the 5 habits and avoid it for a whole day." }, // card 6
      { kind: "recap", text: "Fix one habit a week." }, // card 7
    ], // end of cards
  }, // end of lesson 8
  { // Lesson 9
    id: "storytelling-car", // slug id
    title: "Storytelling with CAR", // lesson name
    level: "hard", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Your story was long, and nobody remembers the point." }, // card 1
      { kind: "concept", text: "CAR = Conflict, Action, Result." }, // card 2
      { kind: "flip", question: "What does a good story start with?", answer: "The conflict, the problem you faced." }, // card 3
      { kind: "flip", question: "What is STAR?", answer: "The interview version of CAR: Situation, Task, Action, Result." }, // extra card
      { kind: "saythis", dont: "Start with 5 minutes of background.", say: "\"Our app crashed before the demo. I debugged it all night. It ran perfectly the next morning.\"" }, // card 4
      { kind: "quiz", question: "Which line is the Result?", options: ["\"The app crashed.\"", "\"I fixed the bug.\"", "\"The demo went smoothly.\""], answerIndex: 2 }, // card 5 (C = 2)
      { kind: "tryit", task: "Tell a 30-second CAR story from one of your own projects." }, // card 6
      { kind: "recap", text: "Conflict, Action, Result. One of each, keep it short." }, // card 7
    ], // end of cards
  }, // end of lesson 9
  { // Lesson 10
    id: "using-humor", // slug id
    title: "Using Humor", // lesson name
    level: "hard", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Everyone respected the serious speaker, but remembered the funny one." }, // card 1
      { kind: "concept", text: "In a normal conversation, switch to a light, funny moment at the right time." }, // card 2
      { kind: "flip", question: "What should humor never do?", answer: "Make fun of the other person." }, // card 3
      { kind: "saythis", dont: "Joke at someone's expense.", say: "\"I debugged for 3 hours and found a missing semicolon. We're best friends now.\"" }, // card 4
      { kind: "quiz", question: "When should you hold back humor?", options: ["When the mood is serious.", "When everyone is smiling.", "While telling a story."], answerIndex: 0 }, // card 5 (A = 0)
      { kind: "tryit", task: "Add one funny line to a story you already tell." }, // card 6
      { kind: "recap", text: "Read the room, keep it light, joke about yourself." }, // card 7
    ], // end of cards
  }, // end of lesson 10
  { // Lesson 11
    id: "staying-calm-in-conflict", // slug id
    title: "Staying Calm in Conflict", // lesson name
    level: "hard", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Someone said something rude, and you replied before thinking." }, // card 1
      { kind: "concept", text: "No react, give respond. 4P = Pause, Process, Plan, Proceed." }, // card 2
      { // voice demo card right after the concept card
        kind: "voicedemo", // voice demo card type
        title: "Hear the difference", // short title for the demo
        examples: [ // wrong vs right voice examples
          { label: "wrong", text: "You always do this! I am so tired of it!", rate: 1.7, pitch: 1.5, tip: "Fast, high and blaming" }, // wrong example
          { label: "right", text: "I need the work done by Friday. | I need the work done by Friday.", rate: 0.85, pitch: 0.9, tip: "Slow, low and calm. Repeat it." }, // right example
        ], // end of examples
      }, // end of voicedemo card
      { kind: "flip", question: "What is the broken record technique?", answer: "Calmly repeat the thing you are serious about, instead of using bad words." }, // card 3
      { kind: "saythis", dont: "\"You always do this!\"", say: "\"I need the work done by Friday.\" Repeat it calmly if needed." }, // card 4
      { kind: "quiz", question: "What is the first step of 4P?", options: ["Proceed.", "Pause.", "Plan."], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Next time you feel annoyed, take one breath before you reply." }, // card 6
      { kind: "recap", text: "Pause, Process, Plan, Proceed. No react, give respond." }, // card 7
    ], // end of cards
  }, // end of lesson 11
  { // Lesson 12
    id: "thinking-fast-under-pressure", // slug id
    title: "Thinking Fast Under Pressure", // lesson name
    level: "hard", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Someone asks a surprise question, and your mind goes blank." }, // card 1
      { kind: "concept", text: "Take a 3-second clarity pause. Then use the 3-2-1 rule: 3 steps, 2 types, 1 thing." }, // card 2
      { // voice demo card right after the concept card
        kind: "voicedemo", // voice demo card type
        title: "Hear the difference", // short title for the demo
        examples: [ // wrong vs right voice examples
          { label: "wrong", text: "{hmm} {uh} I don't know...", rate: 0.8, pitch: 1.0, tip: "Panic and fillers" }, // wrong example
          { label: "right", text: "Let me think. | There are two types. | First, the main one.", rate: 0.9, pitch: 1.0, tip: "Pause first, then give 3 clear points" }, // right example
        ], // end of examples
      }, // end of voicedemo card
      { kind: "flip", question: "What do you do in the first 3 seconds?", answer: "Pause, and find one solid point." }, // card 3
      { kind: "flip", question: "How do you handle a curveball question?", answer: "Pause, breathe, then answer in 3 points." }, // extra card
      { kind: "saythis", dont: "\"Uhh, umm, I don't know...\"", say: "(pause) \"There are 2 types. First...\"" }, // card 4
      { kind: "quiz", question: "What is the best daily practice?", options: ["Speak for 2 minutes on a random topic.", "Read silently.", "Avoid questions."], answerIndex: 0 }, // card 5 (A = 0)
      { kind: "tryit", task: "Pick a random topic (chai, rain, your phone) and speak on it for 2 minutes." }, // card 6
      { kind: "recap", text: "3-second pause, then 3-2-1. Practice 2 minutes daily." }, // card 7
    ], // end of cards
  }, // end of lesson 12
  { // Lesson 13
    id: "calm-and-grounded", // slug id
    title: "Calm and Grounded", // lesson name
    level: "easy", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "Your heart is racing, your hands are shaking, and you have to speak in one minute." }, // card 1
      { kind: "concept", text: "Slow breathing tells your body it is safe. Relax your shoulders, pause, then start." }, // card 2
      { kind: "flip", question: "How should you breathe to calm your nerves?", answer: "Breathe in slowly through your nose, then breathe out even more slowly." }, // card 3
      { kind: "saythis", mode: "do", dont: "Rush into your first sentence with your shoulders up near your ears.", say: "Breathe out, drop your shoulders, pause for one second, then begin." }, // card 4 (physical action)
      { kind: "quiz", question: "What does slow breathing do?", options: ["It tells your body you are safe and calms your nerves.", "It makes you speak faster.", "It hides your voice."], answerIndex: 0 }, // card 5 (A = 0)
      { kind: "tryit", task: "Take 3 slow breaths, drop your shoulders, sit or stand tall, then say your name out loud." }, // card 6
      { kind: "recap", text: "Breathe, drop your shoulders, pause, reset your posture." }, // card 7
    ], // end of cards
  }, // end of lesson 13
  { // Lesson 14
    id: "build-your-confidence", // slug id
    title: "Build Your Confidence", // lesson name
    level: "easy", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You know your topic well, but you still do not feel confident." }, // card 1
      { kind: "concept", text: "Confidence is built, not born. It grows from doing, seeing others like you succeed, honest feedback, calm nerves and reflection." }, // card 2
      { kind: "flip", question: "What are the 5 sources of confidence?", answer: "Mastery experience, seeing others like you succeed, specific honest feedback, managing nerves, and reflection." }, // card 3
      { kind: "saythis", dont: "\"I am bad at speaking. I will mess up.\"", say: "\"I have prepared. I can do this, and I get better every time.\"" }, // card 4
      { kind: "quiz", question: "Which one is a mastery experience?", options: ["Watching a video about speaking.", "Giving a short talk and getting through it.", "Hoping you feel brave."], answerIndex: 1 }, // card 5 (B = 1)
      { kind: "tryit", task: "Make eye contact with one person, use your hands, and say 3 good things about yourself out loud. Then picture yourself as an expert." }, // card 6
      { kind: "recap", text: "Eye contact, hands, positive self-talk, picture yourself as an expert. Confidence grows from doing." }, // card 7
    ], // end of cards
  }, // end of lesson 14
  { // Lesson 15
    id: "clean-speech", // slug id
    title: "Clean Speech", // lesson name
    level: "medium", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You said \"um\" and \"like\" so many times that your message got lost." }, // card 1
      { kind: "concept", text: "Fillers show up when your brain needs time to think. Give it that time with a silent pause." }, // card 2
      { // voice demo card right after the concept card
        kind: "voicedemo", // voice demo card type
        title: "Hear the difference", // short title for the demo
        examples: [ // wrong vs right voice examples
          { label: "wrong", text: "So, {um} like, you know, we should, {uh} like, maybe start", rate: 1.3, pitch: 1.1, tip: "Fillers fill every gap" }, // wrong example
          { label: "right", text: "We should... | start now.", rate: 0.9, pitch: 1.0, tip: "A silent pause instead of a filler" }, // right example
        ], // end of examples
      }, // end of voicedemo card
      { kind: "flip", question: "Why do filler words happen?", answer: "Your mind is searching for the next word, and silence feels scary." }, // card 3
      { kind: "saythis", dont: "\"So, um, like, you know, we should...\"", say: "\"We should... (pause) start now.\"" }, // card 4
      { kind: "quiz", question: "What should you do instead of saying a filler?", options: ["Speak faster.", "Say another filler.", "Pause silently."], answerIndex: 2 }, // card 5 (C = 2)
      { kind: "tryit", task: "Speak for 30 seconds about your day. Every time you want to say a filler, pause instead." }, // card 6
      { kind: "recap", text: "Think, pause, speak. Silence sounds confident." }, // card 7
    ], // end of cards
  }, // end of lesson 15
  { // Lesson 16
    id: "steady-pace", // slug id
    title: "Steady Pace", // lesson name
    level: "medium", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You spoke so fast that nobody could keep up, or so slow that they lost interest." }, // card 1
      { kind: "concept", text: "A good speaking speed is about 130 to 170 words per minute. Slow down and pause on key points." }, // card 2
      { // voice demo card right after the concept card
        kind: "voicedemo", // voice demo card type
        title: "Hear the difference", // short title for the demo
        examples: [ // wrong vs right voice examples
          { label: "wrong", text: "We should start the project today because the deadline is close and everyone needs to finish every step quickly", rate: 1.9, pitch: 1.1, tip: "Too fast, nobody can keep up" }, // wrong example
          { label: "right", text: "We start the project today. | The deadline is close. | So every step matters.", rate: 0.95, pitch: 1.0, tip: "Steady pace, pause on the key point" }, // right example
        ], // end of examples
      }, // end of voicedemo card
      { kind: "flip", question: "What is the ideal speaking pace?", answer: "130 to 170 words per minute." }, // card 3
      { kind: "saythis", dont: "Rush through every sentence at the same speed.", say: "Keep a steady pace, then slow down and pause on your key point." }, // card 4
      { kind: "quiz", question: "Which speed is in the good zone?", options: ["About 150 words per minute.", "About 250 words per minute.", "About 60 words per minute."], answerIndex: 0 }, // card 5 (A = 0)
      { kind: "tryit", task: "Read one paragraph aloud for 1 minute. Count the words and check if you are between 130 and 170." }, // card 6
      { kind: "recap", text: "130 to 170 words per minute. Pause on key points." }, // card 7
    ], // end of cards
  }, // end of lesson 16
  { // Lesson 17
    id: "pitch-command", // slug id
    title: "Pitch Command", // lesson name
    level: "hard", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You get 30 seconds with someone important, and you ramble." }, // card 1
      { kind: "concept", text: "An elevator pitch has 4 parts: Who you are, What you do, Why it matters, and your Ask." }, // card 2
      { // voice demo card right after the concept card
        kind: "voicedemo", // voice demo card type
        title: "Hear the difference", // short title for the demo
        examples: [ // wrong vs right voice examples
          { label: "wrong", text: "{hmm} I do many things, so, yeah...", rate: 1.1, pitch: 0.7, tip: "Mumbled, flat, and no ask" }, // wrong example
          { label: "right", text: "I'm Anjali, a developer. | I build learning apps that help students speak with confidence. | Can I show you a demo?", rate: 0.95, pitch: 1.1, tip: "Clear who, what, and ask" }, // right example
        ], // end of examples
      }, // end of voicedemo card
      { kind: "flip", question: "What is the last part of an elevator pitch?", answer: "The ask: what you want the listener to do next." }, // card 3
      { kind: "saythis", dont: "\"Um, I do many things, so, yeah...\"", say: "\"I'm Anjali, a developer. I build learning apps that help students speak with confidence. Can I show you a demo?\"" }, // card 4
      { kind: "quiz", question: "What does the Ask mean in a pitch?", options: ["Your life story.", "Questions the listener asks you.", "What you want them to do next."], answerIndex: 2 }, // card 5 (C = 2)
      { kind: "tryit", task: "Write your 4-part pitch and say it out loud in 30 seconds." }, // card 6
      { kind: "recap", text: "Who, What, Why, Ask. Keep it under 30 seconds." }, // card 7
    ], // end of cards
  }, // end of lesson 17
  { // Lesson 18
    id: "full-command", // slug id
    title: "Full Command", // lesson name
    level: "hard", // difficulty
    minutes: 3, // estimated time
    cards: [ // the 7 cards
      { kind: "hook", text: "You knew the answers, but the interview still felt shaky." }, // card 1
      { kind: "concept", text: "A strong interview has 3 things: a great first impression, a clear structure, and a strong close." }, // card 2
      { kind: "flip", question: "What are the 3 parts of a strong interview?", answer: "First impression, structure, strong close." }, // card 3
      { kind: "saythis", dont: "Mumble your hello, ramble, and end with \"That's all, I guess.\"", say: "Smile and greet clearly, answer with PREP, and end with \"Thank you. I'm excited about this role.\"" }, // card 4
      { kind: "quiz", question: "Which one is a strong close?", options: ["\"Thank you. I'm excited to contribute to this team.\"", "\"I think that's it, sorry.\"", "Silence and looking away."], answerIndex: 0 }, // card 5 (A = 0)
      { kind: "tryit", task: "Do a 1-minute mock interview: greet, answer one question with PREP, then close." }, // card 6
      { kind: "recap", text: "First impression, structure, strong close." }, // card 7
    ], // end of cards
  }, // end of lesson 18
]; // end of the lessons list
