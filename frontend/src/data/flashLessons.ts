import type { LearnLesson } from "./learnTypes";

export const learnLessons: LearnLesson[] = [
  {
    id: "calm-and-grounded",
    title: "Calm & Grounded",
    recap: "You can begin before the nerves disappear: find support, let one breath settle, and choose your opening.",
    level: "easy",
    order: 1,
    minutes: 5,
    visual: {
      kind: "sequence",
      title: "A steadier start",
      description: "Use a physical cue to make space for a clear first sentence.",
      items: [
        { label: "Feel support", detail: "Notice your feet or the chair." },
        { label: "Ease the breath", detail: "Let one exhale run comfortably longer." },
        { label: "Choose an opening", detail: "Name the first idea you want to share." },
      ],
    },
    playLevelId: "level-calm-grounded",
    video: {
      title: "How to Calm Your Nerves Before a Speech or Presentation",
      url: "https://www.youtube.com/watch?v=D5omDOJfcoY",
    },
    content: [
      {
        type: "paragraph",
        heading: "Settle before you speak",
        paragraphs: [
          "Nerves often show up in the body first: a tight jaw, quick breathing, restless hands, or a voice that starts too fast. You do not have to make the feeling disappear before you speak. The useful goal is to make enough room to choose your first sentence.",
          "A slow, comfortable exhale can interrupt the rush to begin. Let your shoulders drop and feel both feet on the floor. These small physical cues give you a steady place to start, even if some nerves are still there.",
        ],
      },
      {
        type: "steps",
        heading: "A brief reset you can use anywhere",
        steps: [
          { title: "Find the floor", detail: "Stand or sit with both feet supported. Notice the chair or ground holding your weight." },
          { title: "Lengthen one exhale", detail: "Breathe in comfortably, then let the breath out a little more slowly. Do not force a deep breath." },
          { title: "Choose your opening", detail: "Silently name the first idea you want the listener to hear. Begin with that idea rather than an apology for being nervous." },
        ],
      },
      {
        type: "example",
        heading: "Before a team update",
        context: "Ravi has one minute before giving a short update. He notices his speech speeding up while he waits.",
        lines: [
          { speaker: "Ravi", text: "I have the timeline and the current risk. I will start with the timeline." },
          { speaker: "Ravi", text: "The first milestone is complete. The testing delay is the only change." },
        ],
        explanation: "He does not need to sound fearless. A grounded opening gives him time to settle into the conversation.",
      },
      {
        type: "practice",
        heading: "Rehearse your first ten seconds",
        instructions: "Pick a real conversation coming up. Take one comfortable slow exhale, then say only your first sentence at an unhurried pace.",
        successSignal: "You can hear the full first sentence without rushing to the next one.",
      },
      {
        type: "check",
        question: "Your voice is racing before a meeting update. What is the most useful first move?",
        options: [
          "Force a very deep breath and wait until you feel completely calm.",
          "Let one comfortable exhale run slowly, feel your feet, and choose your opening.",
          "Start speaking faster so the update is over sooner.",
        ],
        answerIndex: 1,
        explanation: "The reset is small and repeatable. It helps you choose a pace; it does not require the nerves to vanish.",
      },
    ],
  },
  {
    id: "build-your-confidence",
    title: "Build Your Confidence",
    recap: "Confidence grows through small attempts and specific evidence about what you can already do.",
    level: "easy",
    order: 2,
    minutes: 6,
    visual: {
      kind: "progression",
      title: "Confidence builds from evidence",
      description: "Small attempts give you real experience to learn from.",
      items: [
        { label: "Prepare", detail: "Choose one useful thing to say or ask." },
        { label: "Try a small step", detail: "Take part without demanding perfection." },
        { label: "Notice evidence", detail: "Record what worked and one next step." },
      ],
    },
    playLevelId: "level-build-confidence",
    video: {
      title: "Public Speaking Confidence Isn't Natural. It's Built.",
      url: "https://www.youtube.com/watch?v=fhOCdGrbwsg",
    },
    content: [
      {
        type: "paragraph",
        heading: "Confidence grows from evidence",
        paragraphs: [
          "Confidence is easier to trust when it rests on things you have done. A short conversation you handled well, a question you asked in a meeting, or a talk you finished despite nerves all count as evidence. One awkward moment does not cancel that evidence.",
          "You can build that record through small, chosen attempts. Prepare for the situation, try a step that stretches you without overwhelming you, and review what happened. Specific feedback helps too: ask someone what was clear and where they lost the thread.",
        ],
      },
      {
        type: "list",
        heading: "Make the next attempt useful",
        introduction: "After you speak, look for information rather than a verdict on yourself.",
        items: [
          { title: "Name the action", detail: "Write down what you actually did: asked a follow-up, explained an idea, or stayed in a difficult conversation." },
          { title: "Keep feedback specific", detail: "Ask, \"Which part was easiest to follow?\" instead of \"Was I good?\"" },
          { title: "Choose one next step", detail: "Repeat a skill that worked, or practise one part that needs attention. Do not try to repair everything at once." },
        ],
      },
      {
        type: "example",
        heading: "After a first presentation",
        context: "Leena felt shaky during her update. Her colleague noticed that the project summary was clear but the final request came too late.",
        lines: [
          { speaker: "Leena", text: "I finished the update and answered the question about timing." },
          { speaker: "Colleague", text: "The summary was easy to follow. Put your request near the start next time." },
        ],
        explanation: "Leena has both evidence of progress and one practical adjustment. That is more useful than deciding she is either a natural speaker or a failure.",
      },
      {
        type: "practice",
        heading: "Choose one confidence step",
        instructions: "Write down one communication situation you usually avoid. Break it into a step small enough to try this week, then decide what evidence you will look for afterward.",
        steps: [
          "Example: instead of leading a meeting, ask one prepared question.",
          "Afterward, note what you did and one thing you learned.",
        ],
        successSignal: "Your next step is specific enough that you can tell whether you tried it.",
      },
    ],
  },
  {
    id: "tongue-twisters",
    title: "Tongue Twisters (Articulation Warm-up)",
    recap: "Practise the unclear sound slowly, then bring it back into the phrase at a natural pace.",
    level: "easy",
    order: 3,
    minutes: 7,
    visual: {
      kind: "articulation",
      title: "Clear sounds come from coordinated movement",
      description: "Lips, tongue, and jaw shape sounds; careful repetition helps you notice where clarity slips.",
      items: [
        { label: "Lips", detail: "Close and release for sounds such as P and B." },
        { label: "Tongue", detail: "Move to precise positions for sounds such as TH, L, and R." },
        { label: "Jaw", detail: "Stay loose enough to move without clenching." },
      ],
      sequence: ["Hear the unclear sound", "Slow the phrase", "Practise the sound", "Return to natural speed"],
    },
    playLevelId: "level-1",
    video: {
      title: "A-Z Tongue Twisters for Articulation!",
      url: "https://www.youtube.com/watch?v=-6Rj_svD3bQ",
    },
    content: [
      {
        type: "paragraph",
        heading: "Clear speech is coordinated movement",
        paragraphs: [
          "Articulation is the way your lips, tongue, teeth, and jaw shape the sounds of speech. Your vocal folds make a voice, but precise mouth movements help a listener tell one sound from another. For example, your lips close and release for the first sounds in \"please,\" while your tongue changes position for the sounds in \"three.\"",
          "Some sound sequences are difficult because the mouth has to move quickly from one position to another. When you rush, a sound may blur, a word ending may disappear, or the next word may begin before the first is finished. A tongue twister gives you a short, repeatable place to notice that movement.",
        ],
      },
      {
        type: "list",
        heading: "Try these meaningful sound patterns",
        introduction: "Say each line as a clear sentence first. Notice the marked sound without forcing your jaw.",
        items: [
          { title: "TH", detail: "Three thoughtful speakers thanked their hosts." },
          { title: "S and SH", detail: "Sharon shared six short stories." },
          { title: "PL and BR", detail: "Please bring the blue book before the break." },
          { title: "L and R", detail: "Rita read the letter aloud." },
          { title: "F and FR", detail: "Fresh fruit filled Friday's picnic basket." },
          { title: "Word endings", detail: "Mark packed the crisp green snacks." },
        ],
      },
      {
        type: "steps",
        heading: "Move from careful to conversational",
        introduction: "Speed is the last step. Accuracy gives you useful feedback.",
        steps: [
          { title: "Find the tricky sound", detail: "Choose one line and say it once at your normal speaking pace. Notice exactly where a sound becomes unclear." },
          { title: "Slow it down", detail: "Say the line in small groups of words. Give your lips, tongue, and jaw time to reach each sound." },
          { title: "Repeat with the same clarity", detail: "Say it three times slowly. If one sound slips, pause and practise that word or sound pair on its own." },
          { title: "Add a little speed", detail: "Increase the pace only while the words remain clear. Finish by saying the line naturally, as if it belongs in a real conversation." },
        ],
      },
      {
        type: "example",
        heading: "When \"three\" turns into \"free\"",
        context: "A learner is practising, \"Three thoughtful speakers thanked their hosts.\"",
        lines: [
          { speaker: "Learner", text: "Free thoughtful speakers thanked their hosts." },
          { speaker: "Coach", text: "Pause on \"three.\" Let the tongue come gently forward, then let air pass around it." },
          { speaker: "Learner", text: "Three thoughtful speakers thanked their hosts." },
        ],
        explanation: "The correction targets one sound instead of repeating the whole sentence faster and hoping it improves.",
      },
      {
        type: "practice",
        heading: "Make a two-minute sound check",
        instructions: "Choose one line from the list. Record one natural-speed attempt, practise the difficult sound slowly, then record it again at a comfortable conversational pace.",
        successSignal: "You can name the sound that changed and hear the words more clearly in the second recording.",
      },
    ],
  },
  {
    id: "seven-cs-of-communication",
    title: "The 7 Cs of Communication",
    recap: "Know your point first; then use the seven Cs to check whether the message is accurate, clear, and actionable.",
    level: "easy",
    order: 4,
    minutes: 7,
    visual: {
      kind: "principles",
      title: "Seven checks for one clear message",
      description: "Use the Cs to review how a message reaches the person receiving it.",
      items: [
        { label: "Clarity", detail: "Can the listener find the main point?" },
        { label: "Correctness", detail: "Are the facts and wording accurate?" },
        { label: "Conciseness", detail: "Does each sentence help the listener?" },
        { label: "Courtesy", detail: "Is the tone respectful?" },
        { label: "Concreteness", detail: "Are the details specific?" },
        { label: "Consideration", detail: "Does the message account for the listener's needs?" },
        { label: "Completeness", detail: "Is any essential detail missing?" },
      ],
    },
    playLevelId: "level-2",
    video: {
      title: "7 C's of Effective Communication | Principles of Effective Communication",
      url: "https://www.youtube.com/watch?v=cUMVeF7GxIY",
    },
    content: [
      {
        type: "paragraph",
        heading: "Use the Cs as an editing lens",
        paragraphs: [
          "The 7 Cs are a checklist for making a message easier to understand and act on. They are most useful after you know what you need to say. If you try to judge every word against seven rules while speaking, the checklist becomes a distraction.",
          "This lesson follows the version used in the linked Play challenge: clarity, correctness, conciseness, courtesy, concreteness, consideration, and completeness. Some published versions use a different C, such as coherence, so use the version expected by your audience or workplace.",
        ],
      },
      {
        type: "list",
        heading: "What each C asks you to check",
        items: [
          { title: "Clarity", detail: "Can the listener find the main point without guessing?" },
          { title: "Correctness", detail: "Are the names, dates, facts, and wording accurate?" },
          { title: "Conciseness", detail: "Does each sentence help the listener understand or act?" },
          { title: "Courtesy", detail: "Is the tone respectful, especially when you disagree?" },
          { title: "Concreteness", detail: "Have you used specific details instead of vague phrases?" },
          { title: "Consideration", detail: "Does the message account for what the other person needs to know?" },
          { title: "Completeness", detail: "Is anything essential missing, such as an owner, deadline, or next step?" },
        ],
      },
      {
        type: "example",
        heading: "Turn a vague request into an actionable one",
        context: "A teammate needs a report before a review. The first message leaves the timing and responsibility unclear.",
        lines: [
          { speaker: "First draft", text: "Can someone send the report soon?" },
          { speaker: "Revised", text: "Mina, please send the client report by 3 pm Thursday so I can check the figures before Friday's review." },
        ],
        explanation: "The revision names the owner, deadline, reason, and action. It is still polite, but now the reader can respond or ask a useful question.",
      },
      {
        type: "check",
        question: "Which missing detail most directly prevents the first message from being actionable?",
        options: ["The sender's favorite report format.", "Who owns the task and when it is due.", "A longer greeting."],
        answerIndex: 1,
        explanation: "A clear owner and deadline make the request concrete and complete.",
      },
      {
        type: "practice",
        heading: "Edit one real message",
        instructions: "Choose a message you need to send. Read it once as the recipient, then revise only the parts that make the action, deadline, or tone unclear.",
        successSignal: "The recipient could tell what you need and what happens next.",
      },
    ],
  },
  {
    id: "starting-a-conversation",
    title: "Starting a Conversation",
    recap: "Begin with shared context, follow the other person's answer, and notice whether they want to continue.",
    level: "easy",
    order: 5,
    minutes: 6,
    visual: {
      kind: "conversation",
      title: "Give a conversation somewhere to go",
      description: "A simple opening can lead naturally into shared conversation.",
      items: [
        { label: "Open", detail: "Start with the setting or a genuine observation." },
        { label: "Listen", detail: "Notice the detail the other person chooses to share." },
        { label: "Follow up", detail: "Ask a question that invites their view." },
        { label: "Close kindly", detail: "Let the exchange end naturally when either person needs to go." },
      ],
    },
    playLevelId: "level-3",
    video: {
      title: "How to Start A Conversation: a Step by Step Guide",
      url: "https://www.youtube.com/watch?v=QRK0wLJ5bvY",
    },
    content: [
      {
        type: "paragraph",
        heading: "Give the other person an easy first step",
        paragraphs: [
          "A conversation usually starts more comfortably when it grows from the situation you already share. At a class, you might ask about the assignment. At a community event, you might ask what brought someone there. A small, genuine question is enough; you do not need an impressive opening line.",
          "Then listen to the answer and build from one detail. If the person gives a short answer, looks busy, or turns away, let the exchange end politely. Good conversation includes noticing whether the other person wants to continue.",
        ],
      },
      {
        type: "example",
        heading: "At a workshop break",
        context: "Nora and Dev have both been attending a workshop. Nora wants to speak without making the moment feel like an interview.",
        lines: [
          { speaker: "Nora", text: "How did you find the exercise we just tried?" },
          { speaker: "Dev", text: "The example with the customer complaint was useful." },
          { speaker: "Nora", text: "What made that one work for you?" },
          { speaker: "Dev", text: "It sounded like a situation I had last week." },
        ],
        explanation: "Nora starts from shared context, follows Dev's answer, and gives him room to decide how much to share.",
      },
      {
        type: "steps",
        heading: "A simple way to keep it moving",
        steps: [
          { title: "Open from the moment", detail: "Use a neutral observation or a question about the shared setting." },
          { title: "Ask one open question", detail: "Choose a question that cannot be answered only with yes or no, but keep it easy to decline." },
          { title: "Follow their lead", detail: "Pick up a detail they offered. Share a little about your own experience if it helps the exchange feel balanced." },
          { title: "Close naturally", detail: "When it is time to leave, say so warmly and clearly instead of disappearing mid-conversation." },
        ],
      },
      {
        type: "practice",
        heading: "Prepare two openers",
        instructions: "Think of a place you will be this week. Prepare one question about that shared setting and one follow-up that uses a detail in the answer.",
        steps: [
          "Keep the first question short.",
          "If the person seems busy, accept that signal and end kindly.",
        ],
      },
    ],
  },
  {
    id: "eye-contact-and-body-language",
    title: "Eye Contact & Body Language",
    recap: "Aim for relaxed attention, not a fixed pose; what feels comfortable varies between people and settings.",
    level: "medium",
    order: 6,
    minutes: 6,
    visual: {
      kind: "comparison",
      title: "Body language should feel open, not staged",
      description: "Comfortable signals support attention; forced signals can distract from it.",
      items: [
        { label: "Natural and attentive", detail: "Look toward the speaker, let your shoulders rest, and use gestures that fit your words." },
        { label: "Overcontrolled", detail: "Holding an unbroken stare or keeping every movement rigid can feel uncomfortable." },
      ],
    },
    playLevelId: "level-4",
    video: {
      title: "Master Public Speaking: Using Non-Verbal Body Language to Communicate Confidence",
      url: "https://www.youtube.com/watch?v=nICYT1foSqE",
    },
    content: [
      {
        type: "paragraph",
        heading: "Make your attention easy to read",
        paragraphs: [
          "People notice more than words: where you face, whether your hands are available, and whether your attention stays with the conversation. These cues can support your message, but they are not a reliable mind-reading tool. A listener looking away may be thinking, tired, or more comfortable listening without direct gaze.",
          "Use eye contact as a way to share attention, not as a test of confidence. In a one-to-one conversation, look toward the person naturally, then look away when you need to think. With a group, move your attention between people across complete thoughts rather than sweeping your eyes constantly.",
        ],
      },
      {
        type: "list",
        heading: "Small cues that help a conversation",
        items: [
          { title: "Posture", detail: "Find a balanced position that lets you breathe and move. A comfortable upright posture is more useful than holding a rigid pose." },
          { title: "Hands", detail: "Let gestures show size, direction, or contrast when they help explain an idea. Rest your hands when they have nothing to add." },
          { title: "Face", detail: "Let your expression match the moment. A listening face does not need to be permanently smiling." },
          { title: "Distance and gaze", detail: "Notice the other person's comfort and the setting. Culture, disability, neurodivergence, and personal preference all affect what feels natural." },
        ],
      },
      {
        type: "example",
        heading: "Answering a question in a group",
        context: "Asha is presenting to six colleagues. She tends to look only at the person who asked the question.",
        lines: [
          { speaker: "Asha", text: "The change is ready for testing." },
          { speaker: "Asha", text: "The testing team will start tomorrow, and I will share the results on Friday." },
        ],
        explanation: "She can look toward the questioner at the start, then include the rest of the group as she gives the update. A few comfortable shifts are enough.",
      },
      {
        type: "practice",
        heading: "Review one short recording",
        instructions: "Record a 30-second explanation of something familiar. Watch once with the sound off and note whether your posture, gestures, and attention look comfortable.",
        successSignal: "You identify one cue that supports your message and one small adjustment, rather than judging every movement.",
      },
    ],
  },
  {
    id: "voice-3p",
    title: "Voice 3P: Pitch, Pace, Pause",
    recap: "Use pitch, pace, and pauses as separate choices that help the listener follow your meaning.",
    level: "medium",
    order: 7,
    minutes: 6,
    visual: {
      kind: "principles",
      title: "Three choices shape your voice",
      description: "Adjust one vocal choice at a time to help the listener follow your meaning.",
      items: [
        { label: "Pitch", detail: "Let your voice move naturally to show emphasis." },
        { label: "Pace", detail: "Give important ideas enough time to land." },
        { label: "Pause", detail: "Leave a moment between key thoughts." },
      ],
    },
    playLevelId: "level-5",
    video: {
      title: "3 P's of Effective Communication #Communication",
      url: "https://www.youtube.com/watch?v=uMiIGhqm1SM",
    },
    content: [
      {
        type: "paragraph",
        heading: "Let your voice carry the shape of the idea",
        paragraphs: [
          "Pitch is how high or low your voice sounds. Pace is how quickly you speak. A pause is a moment of silence that gives you time to breathe or lets an important point land. These three choices work together; you do not need to change your voice dramatically to sound engaged.",
          "Try a small shift on the words that matter. A steady voice can still rise when you invite a response, slow down for a key detail, or pause before a conclusion. The aim is to make the structure audible, not to perform an artificial voice.",
        ],
      },
      {
        type: "example",
        heading: "Give one sentence a clear shape",
        context: "Imagine telling a colleague that the team has one decision to make before Friday.",
        lines: [
          { speaker: "Speaker", text: "We have one decision to make before Friday." },
          { speaker: "Speaker", text: "We have one decision / to make before Friday." },
        ],
        explanation: "The pause separates the situation from the deadline. On the second version, let your pitch give a little emphasis to \"one decision\" without pushing your volume.",
      },
      {
        type: "list",
        heading: "Listen for the three choices",
        items: [
          { title: "Pitch", detail: "Does your voice stay on one note, or does it move naturally with questions, emphasis, and finished thoughts?" },
          { title: "Pace", detail: "Can a listener follow the important nouns and numbers, or do they run together?" },
          { title: "Pause", detail: "Do you leave a short space between ideas, especially after a key point or question?" },
        ],
      },
      {
        type: "practice",
        heading: "Make one deliberate recording",
        instructions: "Read a short paragraph aloud. Mark one important word and one natural pause. Record it twice, changing only those two choices on the second attempt.",
        successSignal: "The second recording sounds clearer to you without becoming louder or theatrical.",
      },
      {
        type: "check",
        question: "A listener needs a moment to absorb your main point. Which of the 3 Ps helps most directly?",
        options: ["A short pause after the point.", "A faster pace through the next sentence.", "A much higher pitch on every word."],
        answerIndex: 0,
        explanation: "A pause gives the idea room to land and gives you time to begin the next thought deliberately.",
      },
    ],
  },
  {
    id: "prep-structure-your-answer",
    title: "PREP: Structure Your Answer",
    recap: "Make your point, explain why, give one example, and return to the point.",
    level: "medium",
    order: 8,
    minutes: 7,
    visual: {
      kind: "sequence",
      title: "PREP gives an answer a clear route",
      description: "Make your point, support it, then return to the point.",
      items: [
        { label: "Point", detail: "State your answer directly." },
        { label: "Reason", detail: "Explain why you think so." },
        { label: "Example", detail: "Give one specific piece of evidence." },
        { label: "Point", detail: "Close by restating the answer." },
      ],
    },
    playLevelId: "level-6",
    video: {
      title: "The PREP Framework: How To Communicate Confidently In Any Situation!",
      url: "https://www.youtube.com/watch?v=2zvvQj9ezWg",
    },
    content: [
      {
        type: "paragraph",
        heading: "Give the listener a path through your answer",
        paragraphs: [
          "PREP stands for Point, Reason, Example, Point. Start with the answer you want remembered. Explain why you hold it, offer one example that makes the reason concrete, then return to the point so the listener knows where you landed.",
          "The final point is not a request to repeat the whole answer. It is a short return to your position. PREP works well when someone asks for a view, a recommendation, or a choice. It is less useful when the question needs a careful story or a detailed technical explanation.",
        ],
      },
      {
        type: "steps",
        heading: "Build the four parts",
        steps: [
          { title: "Point", detail: "Answer the question directly in one sentence." },
          { title: "Reason", detail: "Give the main reason behind your answer. Choose the strongest reason, not every reason." },
          { title: "Example", detail: "Use a brief real situation, fact, or comparison that supports that reason." },
          { title: "Point again", detail: "Close by restating your recommendation in a few words." },
        ],
      },
      {
        type: "example",
        heading: "Answering a project question",
        context: "A teammate asks whether the team should test the new sign-up flow with a small group first.",
        lines: [
          { speaker: "Point", text: "Yes, we should test it with a small group first." },
          { speaker: "Reason", text: "That lets us catch confusing steps before the full release." },
          { speaker: "Example", text: "In the last release, two new users missed the verification link." },
          { speaker: "Point", text: "A short trial will show whether this flow fixes that problem." },
        ],
        explanation: "Each sentence has a job. If the listener already understands the point, you can shorten the example rather than adding more background.",
      },
      {
        type: "practice",
        heading: "Answer a real question in four moves",
        instructions: "Choose a question you may be asked at work, school, or in an interview. Draft one sentence for each PREP step, then say the answer aloud without announcing the labels.",
        successSignal: "The listener can tell your answer and the reason for it before you finish.",
      },
    ],
  },
  {
    id: "listen-like-a-pro",
    title: "Listen Like a Pro",
    recap: "Listen for the speaker's meaning, check what you understood, and respond to what they actually said.",
    level: "medium",
    order: 9,
    minutes: 7,
    visual: {
      kind: "sequence",
      title: "A clear response starts with listening",
      description: "Use these steps for one turn, then listen again as the conversation continues.",
      items: [
        { label: "Notice", detail: "Give attention to the speaker's words and tone." },
        { label: "Reflect", detail: "Summarize the main idea in your own words." },
        { label: "Clarify", detail: "Ask about anything you may have missed." },
        { label: "Respond", detail: "Answer what the person actually said." },
      ],
    },
    playLevelId: "level-7",
    video: {
      title: "Active Listening Skills",
      url: "https://www.youtube.com/watch?v=7wUCyjiyXdg",
    },
    content: [
      {
        type: "paragraph",
        heading: "Listen for what the person needs from you",
        paragraphs: [
          "When someone shares a problem, it is tempting to prepare your advice while they are still speaking. That can make them feel hurried or misunderstood. Stay with their account long enough to learn both what happened and what matters to them about it.",
          "You do not have to guess perfectly. A brief paraphrase lets the other person correct you: \"It sounds like the change came too late for you to plan.\" Then ask whether they want you to listen, help think through options, or take an action. Advice is more useful when the person wants it.",
        ],
      },
      {
        type: "example",
        heading: "A colleague talks about a missed deadline",
        context: "Mina is frustrated because a late change affected her evening plans.",
        lines: [
          { speaker: "Mina", text: "The request changed again just before the deadline." },
          { speaker: "You", text: "The late change left you without time to plan. Have I got that right?" },
          { speaker: "Mina", text: "Yes. I mostly need to work out what to tell the client." },
          { speaker: "You", text: "Would it help to draft that message together?" },
        ],
        explanation: "The listener checks their understanding before offering a next step. Mina stays in charge of what kind of help she wants.",
      },
      {
        type: "list",
        heading: "Three useful listening moves",
        items: [
          { title: "Stay with the speaker", detail: "Let them finish a thought before you bring in your own similar story." },
          { title: "Reflect the meaning", detail: "Summarize the point or feeling you heard, using your own words and leaving room for correction." },
          { title: "Ask what would help", detail: "When the person seems ready, ask whether they want listening, ideas, or practical help." },
        ],
      },
      {
        type: "check",
        question: "A friend says they are upset about a decision at work. What is a useful next move?",
        options: [
          "Immediately explain what you would have done.",
          "Reflect what you heard and ask whether they want advice or a listening ear.",
          "Change the subject so they can stop thinking about it.",
        ],
        answerIndex: 1,
        explanation: "Checking what the person needs avoids turning listening into unsolicited problem-solving.",
      },
      {
        type: "practice",
        heading: "Try a two-minute listening turn",
        instructions: "Ask someone about a choice or challenge they are comfortable discussing. Listen without interrupting, then summarize their main point and ask if you understood.",
        successSignal: "The speaker confirms or corrects your summary before you offer a solution.",
      },
    ],
  },
  {
    id: "five-habits-to-stop",
    title: "Five Habits to Stop",
    recap: "Choose one habit to notice and practise one useful alternative at a time.",
    level: "medium",
    order: 10,
    minutes: 7,
    visual: {
      kind: "habit-grid",
      title: "Five habits that make messages harder to follow",
      description: "Notice the habit, then choose a clearer action in its place.",
      items: [
        { label: "Overexplaining", detail: "Give the answer first; add only useful context." },
        { label: "Hedging every request", detail: "Keep the courtesy, but make the request plain." },
        { label: "Interrupting to agree", detail: "Let the speaker finish before responding." },
        { label: "Filling every silence", detail: "Wait a beat instead of adding another sentence." },
        { label: "Leaving the next step vague", detail: "Name who will follow up and when." },
      ],
    },
    playLevelId: "level-8",
    video: {
      title: "5 Powerful Habits to Improve Your Communication Skills!",
      url: "https://www.youtube.com/watch?v=nFQ-fSV10n0",
    },
    content: [
      {
        type: "paragraph",
        heading: "Notice the habit before trying to fix it",
        paragraphs: [
          "Communication habits usually started for a reason: to avoid conflict, fill silence, show politeness, or make sure people understand. They become costly when they stop serving the situation. Pick one pattern to observe; trying to change five habits at once usually makes practice harder.",
          "The aim is not to police every word or gesture. Ask what the habit does to the exchange. Does it hide your request, take up the other person's turn, or leave them unsure what you will do next?",
        ],
      },
      {
        type: "list",
        heading: "Five patterns worth noticing",
        items: [
          { title: "Explaining past the point", detail: "Extra background can bury the answer. Give the answer first; add detail when the listener needs it." },
          { title: "Hedging every request", detail: "Several apologies or \"maybe\" phrases can make a clear request hard to hear. Keep the courtesy and make the request itself plain." },
          { title: "Interrupting to agree", detail: "Finishing someone's sentence can take their turn away, even when you mean to show enthusiasm. Let them finish, then respond." },
          { title: "Filling every silence", detail: "A pause can be thinking time. Wait a beat before adding another sentence." },
          { title: "Leaving the next step vague", detail: "A warm conversation can still end without agreement. Name who will follow up and when." },
        ],
      },
      {
        type: "example",
        heading: "Keep a request clear and considerate",
        context: "A project lead needs an update before a planning meeting.",
        lines: [
          { speaker: "Lead", text: "Sorry to bother you, and maybe you are busy, but if you get a chance could you possibly send an update?" },
          { speaker: "Lead", text: "Could you send me the testing status by 2 pm? I need it for the 3 pm planning meeting." },
        ],
        explanation: "The second request gives a clear action and reason. A respectful tone does not require hiding what you need.",
      },
      {
        type: "practice",
        heading: "Track one habit for a day",
        instructions: "Choose one pattern from the list. Notice when it appears, what was happening just before it, and what the other person needed. At the end of the day, choose one small alternative to try next time.",
        successSignal: "You can describe the situation that triggers the habit without judging yourself for having it.",
      },
    ],
  },
  {
    id: "clean-speech",
    title: "Clean Speech",
    recap: "Notice fillers, pause when you need time, finish your thought, and continue naturally.",
    level: "medium",
    order: 11,
    minutes: 6,
    visual: {
      kind: "sequence",
      title: "From filler to a clear thought",
      description: "Notice a filler, pause instead, finish the thought, then continue naturally.",
      items: [
        { label: "Notice filler words", detail: "Notice when a word like um or uh appears." },
        { label: "Pause", detail: "Let a quiet moment give you time to think." },
        { label: "Complete the thought", detail: "Finish the idea you started in a clear sentence." },
        { label: "Continue naturally", detail: "Begin the next idea at your usual pace." },
      ],
    },
    playLevelId: "level-clean-speech",
    video: {
      title: "How to Stop Saying Um: A Voice Coach's Simple Fix for Filler Words",
      url: "https://www.youtube.com/watch?v=dowT-JGKQP0",
    },
    content: [
      {
        type: "paragraph",
        heading: "Make room for the thought",
        paragraphs: [
          "Words such as \"um,\" \"uh,\" and \"like\" are common in spontaneous speech. They can help hold a turn while you think. They become distracting when they appear so often that the listener has trouble following the idea.",
          "Notice when your fillers show up. Some people use them before a difficult word, after a question, or when they are speaking faster than they can plan. A pause is one option, but the goal is not to erase every natural feature of your voice.",
        ],
      },
      {
        type: "steps",
        heading: "Find your own pattern",
        steps: [
          { title: "Record a short answer", detail: "Speak for one minute about a familiar topic without preparing a script." },
          { title: "Listen for one filler", detail: "Count only one word, such as \"um.\" Notice where it appears, rather than rating the whole recording." },
          { title: "Try a quiet pause", detail: "At the next moment you need to think, finish the phrase, let your lips rest, and continue when the next idea is ready." },
        ],
      },
      {
        type: "example",
        heading: "Replacing a rushed bridge",
        context: "A speaker is explaining a change in a meeting and needs a moment to recall the date.",
        lines: [
          { speaker: "First attempt", text: "We changed the plan, um, last Thursday, and, uh, the results came in today." },
          { speaker: "Second attempt", text: "We changed the plan last Thursday. The results came in today." },
        ],
        explanation: "The full stop gives the speaker a natural planning space. The meaning stays the same, but the listener can hear where one thought ends.",
      },
      {
        type: "practice",
        heading: "Practise one pause",
        instructions: "Explain a familiar process for 30 seconds. When you need to choose the next word, pause at the end of the phrase instead of filling the middle of it.",
        successSignal: "Your message remains natural and understandable, even if an occasional filler remains.",
      },
    ],
  },
  {
    id: "steady-pace",
    title: "Steady Pace",
    recap: "Let the listener set the pace: slow down for important ideas and keep familiar details conversational.",
    level: "medium",
    order: 12,
    minutes: 6,
    visual: {
      kind: "spectrum",
      title: "Find a pace the listener can follow",
      description: "Aim for conversational speed, with room to adjust for the idea and the audience.",
      items: [
        { label: "Rushed", detail: "Words blur and important details pass too quickly." },
        { label: "Steady", detail: "The listener can follow the idea and its key details." },
        { label: "Overly slow", detail: "The thread can feel broken when every phrase is stretched." },
      ],
    },
    playLevelId: "level-steady-pace",
    video: {
      title: "Examples of Good Speaking Pace During a Presentation",
      url: "https://www.youtube.com/watch?v=zgjazpnyzYY",
    },
    content: [
      {
        type: "paragraph",
        heading: "Help the listener keep up",
        paragraphs: [
          "A steady pace is not one fixed speed. Familiar details can move along; a new name, number, or important decision may need more space. If every sentence arrives at the same speed, listeners have little help deciding what to remember.",
          "Notice what happens when you speak quickly: word endings may blur and breaths get short. Speaking extremely slowly can also make an explanation hard to follow. Use complete thought groups, and let a brief pause separate one idea from the next.",
        ],
      },
      {
        type: "example",
        heading: "Make the important detail audible",
        context: "A team member needs to report a deadline change and its effect.",
        lines: [
          { speaker: "Rushed", text: "The client moved the review to Thursday so we need all the final files by Wednesday afternoon." },
          { speaker: "Steadier", text: "The client moved the review to Thursday. (pause) We need the final files by Wednesday afternoon." },
        ],
        explanation: "The second version gives the listener a moment to register the change before hearing the action it requires.",
      },
      {
        type: "list",
        heading: "Adjust your pace to the moment",
        items: [
          { title: "Slow down", detail: "Use a little more space for instructions, unfamiliar terms, numbers, and decisions." },
          { title: "Keep moving", detail: "Do not stretch a sentence just to sound calm. If an idea is familiar, let it flow." },
          { title: "Check the room", detail: "A puzzled expression or a request to repeat something is useful feedback. Rephrase or pause rather than simply getting louder." },
        ],
      },
      {
        type: "practice",
        heading: "Find a pace that serves your message",
        instructions: "Record a one-minute explanation. Mark two places where a listener needs time, then record again with a short pause at those points.",
        successSignal: "The important details stand out, while the rest of your speech still sounds like you.",
      },
    ],
  },
  {
    id: "storytelling-with-car",
    title: "Storytelling with CAR",
    recap: "Name the conflict, explain the action you took, and make the result easy to understand.",
    level: "hard",
    order: 13,
    minutes: 8,
    visual: {
      kind: "story-arc",
      title: "A story with a clear result",
      description: "CAR keeps a short example focused on what happened and what you did.",
      items: [
        { label: "Conflict", detail: "Name the problem or tension that made action necessary." },
        { label: "Action", detail: "Explain the steps you took." },
        { label: "Result", detail: "Share what changed or what you learned." },
      ],
    },
    playLevelId: "level-9",
    video: {
      title: "How to Answer, \"Tell Me About a Challenge\" Using the CAR Method",
      url: "https://www.youtube.com/watch?v=eRbfSU4NdzQ",
    },
    content: [
      {
        type: "paragraph",
        heading: "Tell one clear arc",
        paragraphs: [
          "CAR gives a short story a beginning, middle, and end: Conflict, Action, Result. In the linked video, the C is called Challenge. For this course and the Play challenge, treat it as the problem or tension that made action necessary.",
          "The listener needs enough context to understand the stakes, but not every detail of the backstory. Spend most of the story on what you did and what changed. Be accurate about your part; a strong example does not need an exaggerated result.",
        ],
      },
      {
        type: "steps",
        heading: "Choose details that move the story",
        steps: [
          { title: "Conflict or challenge", detail: "Name the specific obstacle and why it mattered at that moment." },
          { title: "Action", detail: "Explain the steps you personally took. Use clear verbs and separate your work from the team's work." },
          { title: "Result", detail: "Say what happened. Use a concrete outcome when you have one, and be honest if the result was partial." },
          { title: "Reflection", detail: "If useful, add one sentence about what you would carry into a similar situation. Keep the original arc intact." },
        ],
      },
      {
        type: "example",
        heading: "A short project story",
        context: "A release was at risk because a sign-in error appeared during final testing.",
        lines: [
          { speaker: "Conflict", text: "Two days before release, several new users could not verify their accounts." },
          { speaker: "Action", text: "I reproduced the issue, found that the message link expired too soon, and worked with a teammate to update and retest it." },
          { speaker: "Result", text: "The test group completed sign-in, and we delayed the release by one day to check the fix." },
        ],
        explanation: "The story gives the problem, the speaker's contribution, and an honest result without adding unrelated history.",
      },
      {
        type: "practice",
        heading: "Shape a story you can stand behind",
        instructions: "Choose a real challenge from work, study, volunteering, or daily life. Write one sentence for the conflict, two for your action, and one for the result. Practise it in about a minute.",
        successSignal: "A listener can tell what the challenge was and what you personally did.",
      },
    ],
  },
  {
    id: "using-humor",
    title: "Using Humor",
    recap: "Humor is optional; use it only when it fits the audience, the moment, and the point you want to make.",
    level: "hard",
    order: 14,
    minutes: 6,
    visual: {
      kind: "humor-filter",
      title: "A good joke fits the room",
      description: "Check relevance, timing, and audience before deciding whether to use a humorous line.",
      items: [
        { label: "Relevant", detail: "Does it connect to the moment or shared topic?" },
        { label: "Kind", detail: "Could someone in the room feel targeted or exposed?" },
        { label: "Well timed", detail: "Is there space for it without interrupting an important moment?" },
      ],
    },
    playLevelId: "level-10",
    video: {
      title: "Finding the Funny - The Power of Humor in Public Speaking",
      url: "https://www.youtube.com/watch?v=UWyuDO_Ouvs",
    },
    content: [
      {
        type: "paragraph",
        heading: "Humor works best when it includes the room",
        paragraphs: [
          "A light observation can make a presentation feel more human, but humor is not a requirement for every speaker or every moment. It works when the audience understands the situation and does not have to wonder who is being targeted.",
          "Start with something you genuinely noticed: a harmless mismatch, a familiar inconvenience, or your own small mistake. Give the line a little space, then continue. If it does not get a laugh, do not explain it or blame the audience; simply carry on with the point.",
        ],
      },
      {
        type: "list",
        heading: "Read the moment before adding a joke",
        items: [
          { title: "Check the stakes", detail: "A formal update, a serious disclosure, or a tense disagreement may need care more than levity." },
          { title: "Choose a safe target", detail: "A situation or your own harmless habit is safer than a person's identity, vulnerability, or lower status." },
          { title: "Keep the point", detail: "If the joke only distracts from your message, leave it out." },
          { title: "Notice the response", detail: "A smile, silence, or discomfort tells you whether to continue in that direction." },
        ],
      },
      {
        type: "example",
        heading: "A small line in a presentation",
        context: "A speaker is explaining how a team learned to check its work before a release.",
        lines: [
          { speaker: "Speaker", text: "We added one final checklist. It is the only document on the project that has become shorter every week." },
        ],
        explanation: "The humor comes from the team's own process, not from singling out a colleague. The speaker can move straight back to the practical lesson.",
      },
      {
        type: "practice",
        heading: "Find one low-risk observation",
        instructions: "Think of a harmless, familiar moment from your own work or daily routine. Write one line about the situation, then check whether it could embarrass or exclude someone in the room.",
        successSignal: "The line feels natural in your voice and the message still makes sense without it.",
      },
    ],
  },
  {
    id: "staying-calm-in-conflict",
    title: "Staying Calm in Conflict",
    recap: "Pause, show you heard the concern, name the issue, and agree on a clear next step.",
    level: "hard",
    order: 15,
    minutes: 8,
    visual: {
      kind: "conflict-path",
      title: "Move from tension toward a workable next step",
      description: "A pause can help you hear the concern and respond to the issue rather than the heat.",
      items: [
        { label: "Pause", detail: "Give yourself a moment before replying." },
        { label: "Acknowledge", detail: "Show that you heard the concern." },
        { label: "Name the issue", detail: "Be specific about what needs to change." },
        { label: "Agree on a next step", detail: "Choose one action both people can understand." },
      ],
    },
    playLevelId: "level-11",
    video: {
      title: "How to Control Your Emotions During a Difficult Conversation: The Harvard Business Review Guide",
      url: "https://www.youtube.com/watch?v=OntE3tCaUR0",
    },
    content: [
      {
        type: "paragraph",
        heading: "Slow the exchange enough to understand it",
        paragraphs: [
          "Conflict often makes people respond to the sharpest part of a sentence instead of the issue underneath it. A brief pause can help you separate what you observed from what you are assuming. It also gives you a chance to decide whether this is a good time to continue.",
          "Staying calm does not mean agreeing or giving up a boundary. You can describe the effect of a decision, ask for a change, or end a conversation that has become unsafe. If there is a risk of harm, prioritize distance and appropriate support over a communication technique.",
        ],
      },
      {
        type: "steps",
        heading: "Bring the conversation back to the issue",
        steps: [
          { title: "Pause", detail: "Take a breath and lower the speed of your reply. If needed, ask to return to the discussion later." },
          { title: "Describe what happened", detail: "Use a specific event rather than a judgment about the other person's character." },
          { title: "Explain the effect", detail: "Say what the event changed for you, the work, or the agreement." },
          { title: "Make a clear request", detail: "Ask for one practical next step. Listen to the response before deciding what boundary or follow-up you need." },
        ],
      },
      {
        type: "example",
        heading: "A missed handoff",
        context: "A report was not passed to the next shift, and the next person had to repeat the work.",
        lines: [
          { speaker: "Sam", text: "The report was not in the shared folder at handoff yesterday. I had to repeat the checks this morning." },
          { speaker: "Alex", text: "I was waiting for one result and lost track of the upload." },
          { speaker: "Sam", text: "Thanks for explaining. Can we add the result as pending and leave a note before the shift ends?" },
        ],
        explanation: "Sam names the event and its effect, then makes a request about the process. The conversation can still include disagreement about how to prevent it next time.",
      },
      {
        type: "practice",
        heading: "Prepare one difficult sentence",
        instructions: "Choose a low-stakes disagreement. Write one factual opening, one sentence about its impact, and one request. Remove words that guess the other person's motives.",
        successSignal: "Your request is specific and you can say it without attacking the person's character.",
      },
    ],
  },
  {
    id: "thinking-fast-under-pressure",
    title: "Thinking Fast Under Pressure",
    recap: "A brief pause gives you time to find the point and choose a simple way to answer.",
    level: "hard",
    order: 16,
    minutes: 7,
    visual: {
      kind: "progression",
      title: "Create a little thinking room",
      description: "A brief pause and a simple structure can turn pressure into a response you can follow.",
      items: [
        { label: "Pause", detail: "Take one breath before answering." },
        { label: "Find your point", detail: "Decide what the listener most needs to know." },
        { label: "Choose a route", detail: "Use a reason or one example to support the point." },
        { label: "Answer simply", detail: "Finish the thought before adding more." },
      ],
    },
    playLevelId: "level-12",
    video: {
      title: "How to Answer ANY Question (Even If You Don't Know The Answer!)",
      url: "https://www.youtube.com/watch?v=Bhn71mwOjsA",
    },
    content: [
      {
        type: "paragraph",
        heading: "You are allowed to take a moment",
        paragraphs: [
          "A surprise question can make you feel that an answer must arrive immediately. It does not. A short pause, a sip of water, or a clarifying question can give you time to understand what is being asked.",
          "Then answer the question you heard, not every possible question it might contain. Lead with one useful point, support it with a reason or example, and stop when the listener has enough. If you do not know, say what you can confirm and what you would need to check.",
        ],
      },
      {
        type: "steps",
        heading: "A response when your mind goes blank",
        steps: [
          { title: "Buy a moment honestly", detail: "Say, \"Let me think about that for a moment,\" or take a quiet breath." },
          { title: "Clarify the scope", detail: "If the question is broad, ask which part matters most or state the part you will answer first." },
          { title: "Choose a simple shape", detail: "Give one point and one supporting reason or example. Add a second point only if it helps." },
          { title: "Finish cleanly", detail: "Summarize your answer or name the information you still need to verify." },
        ],
      },
      {
        type: "example",
        heading: "A question in a project review",
        context: "A manager asks why the latest estimate changed while the team is reviewing a launch plan.",
        lines: [
          { speaker: "Engineer", text: "Let me separate the two changes. The estimate increased because testing found a second issue." },
          { speaker: "Engineer", text: "I can confirm the first fix is complete. I will check the second issue's scope and send a revised estimate this afternoon." },
        ],
        explanation: "The answer stays within what the speaker knows and gives a clear next step for what remains uncertain.",
      },
      {
        type: "practice",
        heading: "Practise a pause and a clear answer",
        instructions: "Ask a partner to give you an unexpected but familiar question. Pause for a breath, answer with one point and one example, and finish in under a minute.",
        successSignal: "You respond to the question instead of filling the silence with guesses.",
      },
    ],
  },
  {
    id: "pitch-command",
    title: "Pitch Command",
    recap: "Shape your elevator pitch for the listener: explain your work, offer relevant evidence, and invite a next step.",
    level: "hard",
    order: 17,
    minutes: 8,
    visual: {
      kind: "pitch-outline",
      title: "A concise introduction that opens a conversation",
      description: "Give the listener a clear picture of your work and an easy way to continue.",
      items: [
        { label: "Role", detail: "Say what you do in language this listener knows." },
        { label: "Focus", detail: "Name the problem, audience, or work you connect with." },
        { label: "Evidence", detail: "Offer one relevant project or result." },
        { label: "Invitation", detail: "Ask a question or suggest a natural next step." },
      ],
    },
    playLevelId: "level-pitch-command",
    video: {
      title: "How to Create the Perfect Elevator Pitch - Plus Examples",
      url: "https://www.youtube.com/watch?v=Qncmc-yx3gI",
    },
    content: [
      {
        type: "paragraph",
        heading: "Make a short introduction useful to this listener",
        paragraphs: [
          "An elevator pitch is a brief introduction to what you do, what kind of problem you care about, and what conversation you hope to have next. It is not a compressed life story. The useful details depend on who is listening and why you are meeting.",
          "A strong version sounds like you, uses ordinary words, and leaves room for the other person. You might be looking for advice, a possible collaboration, or simply a chance to explain your work. One clear invitation is better than a string of requests.",
        ],
      },
      {
        type: "steps",
        heading: "Build a version that fits the moment",
        steps: [
          { title: "Introduce your role", detail: "Name what you do in language the listener is likely to understand." },
          { title: "Choose a useful focus", detail: "Say what problem, audience, or kind of work your role connects to." },
          { title: "Add one piece of proof", detail: "Mention a relevant project, result, or experience. Keep it accurate and brief." },
          { title: "Invite a next step", detail: "Ask one easy question or offer a simple follow-up that suits the setting." },
        ],
      },
      {
        type: "example",
        heading: "At a community technology event",
        context: "A developer meets someone who works with adult learners.",
        lines: [
          { speaker: "Developer", text: "I build learning apps for people who want to practise speaking at work." },
          { speaker: "Developer", text: "I am testing short exercises that fit into a busy day. What communication skills do your learners ask to practise most?" },
        ],
        explanation: "The introduction gives a clear area of work and opens a conversation about the listener's interests. It does not try to prove everything in one breath.",
      },
      {
        type: "practice",
        heading: "Make two versions",
        instructions: "Write a version for a person who already knows your field and a version for someone new to it. Keep the purpose the same, but change the explanation and invitation to fit each listener.",
        successSignal: "Each version sounds natural aloud and gives the listener a clear way to respond.",
      },
    ],
  },
  {
    id: "full-command",
    title: "Full Command",
    recap: "Use the interview to share clear evidence, listen carefully, and learn whether the role fits you too.",
    level: "hard",
    order: 18,
    minutes: 8,
    visual: {
      kind: "integration",
      title: "Communication skills work together",
      description: "A clear message depends on what you say, how you deliver it, and how you respond.",
      items: [
        { label: "Clarity", detail: "Organize the idea so it is easy to follow." },
        { label: "Voice", detail: "Use pace, pitch, and pauses with intention." },
        { label: "Presence", detail: "Stay grounded and responsive to the room." },
        { label: "Listening", detail: "Make space for the other person's meaning." },
      ],
    },
    playLevelId: "level-full-command",
    video: {
      title: "How to Communicate Confidently in an Interview",
      url: "https://www.youtube.com/watch?v=5dP-ewagZNQ",
    },
    content: [
      {
        type: "paragraph",
        heading: "Treat an interview as a two-way conversation",
        paragraphs: [
          "An interview answer needs to give the interviewer useful evidence, not a perfect performance. Listen for the question behind the wording, choose one relevant example, and make your part in it clear. A pause to think is better than an answer that wanders away from the question.",
          "You can also help the conversation with a brief opening, a clear answer, and a thoughtful question at the end. You do not need to memorize a script. Prepare a few examples and practise explaining them in your own words.",
        ],
      },
      {
        type: "list",
        heading: "Prepare evidence, not speeches",
        items: [
          { title: "A challenge", detail: "Choose a time you faced a real obstacle and can explain your own actions." },
          { title: "Working with others", detail: "Prepare an example that shows how you listened, handled a difference, or shared responsibility." },
          { title: "Learning", detail: "Think of a mistake or change that taught you something you now use. Keep the account honest and focused." },
          { title: "Your questions", detail: "Prepare questions about the work, team, or expectations so you can judge whether the role fits you too." },
        ],
      },
      {
        type: "example",
        heading: "Answering, \"Tell me about a challenge\"",
        context: "The interviewer wants to understand how you respond when a plan runs into a problem.",
        lines: [
          { speaker: "Candidate", text: "Our event registration page stopped sending confirmations the day before launch." },
          { speaker: "Candidate", text: "I checked the logs, found a configuration change, and worked with the coordinator to contact people who had registered." },
          { speaker: "Candidate", text: "We restored the messages that afternoon and added a test to the launch checklist." },
        ],
        explanation: "The answer gives context, actions, and a result. The interviewer can ask about any part without having to sort through a long backstory.",
      },
      {
        type: "practice",
        heading: "Run a short mock interview",
        instructions: "Choose one question and answer it aloud in about a minute. Ask a listener to tell you what they learned about your actions and what detail they still want to know.",
        steps: [
          "Start with the part of the example that answers the question.",
          "Give enough context to make your action understandable.",
          "End with what happened or what you learned.",
        ],
        successSignal: "Your example gives evidence the interviewer can follow, and you leave room for a follow-up.",
      },
    ],
  },
];
