import { useState, useRef, useEffect } from 'react';
import { useAuth } from '@/contexts/AuthContext';
import { supabase } from '@/integrations/supabase/client';
import { streamCompanionResponse } from '@/lib/companion/geminiClient';
import { ChatMessage, UserContext, CompanionTask } from '@/lib/companion/types';
import { AnamAvatar } from '@/components/companion/AnamAvatar';
import { isAnamLive, stopLocalVoice } from '@/lib/anamSession';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/textarea';
import { useToast } from '@/hooks/use-toast';
import { 
  Send, 
  Sparkles, 
  Bookmark, 
  RotateCcw, 
  Copy, 
  Check, 
  Bot, 
  User, 
  Loader2,
  Lightbulb,
  Volume2,
  VolumeX
} from 'lucide-react';

interface CompanionChatProps {
  context: UserContext;
  onRefreshContext?: () => void;
}

const QUICK_PROMPTS = [
  { icon: Lightbulb, label: 'Review my speaking confidence', prompt: 'Can you review my recent speech analysis metrics and give me 2 actionable pointers for my next video?' },
  { icon: Bookmark, label: 'Daily reflection & gratitude', prompt: 'Help me do a quick 3-minute evening reflection on what went well today and how my habits held up.' },
  { icon: Sparkles, label: 'Align with my core goals', prompt: 'Based on my stated goals and grounding anchors, what should be my primary focus for tomorrow?' },
  { icon: Lightbulb, label: 'Speech pacing & filler words tip', prompt: 'How can I stay calm and eliminate filler words when presenting complex ideas under pressure?' },
];

const TEST_VOICE_TEXT = "Hi, I'm Ananya, your speaking coach. Let's make your voice clear and confident.";

export function CompanionChat({ context, onRefreshContext }: CompanionChatProps) {
  const { user } = useAuth();
  const { toast } = useToast();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [isStreaming, setIsStreaming] = useState(false);
  const [copiedIndex, setCopiedIndex] = useState<number | null>(null);
  const [savedIndex, setSavedIndex] = useState<number | null>(null);
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const messagesRef = useRef<ChatMessage[]>([]);
  const taskDeliveredKeyRef = useRef<string | null>(null);
  // Real voice: browser text-to-speech so the user can HEAR the bot.
  const [voiceEnabled, setVoiceEnabled] = useState(true);
  const [botSpeakingNow, setBotSpeakingNow] = useState(false);
  const [anamStatus, setAnamStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [anamReplayToken, setAnamReplayToken] = useState(0);
  const [testVoiceText, setTestVoiceText] = useState<string | null>(null);
  const anamStatusRef = useRef<'loading' | 'ready' | 'error'>('loading');
  const utteranceRef = useRef<SpeechSynthesisUtterance | null>(null);

  const stripMarkdown = (text: string): string =>
    text
      .replace(/[*_`#]/g, '')
      .replace(/\[([^\]]+)\]\([^)]+\)/g, '$1')
      .replace(/^\s*[-•]\s*/gm, '')
      .replace(/\s+/g, ' ')
      .trim();

  const speakBot = (text: string) => {
    const clean = stripMarkdown(text);
    if (!clean || typeof window === 'undefined' || !window.speechSynthesis) return;
    // When Anam is live anywhere in the app, the avatar's own synced voice
    // speaks. Browser TTS is fallback only and must never overlap it.
    if (anamStatusRef.current === 'ready' || isAnamLive()) return;
    stopLocalVoice();
    const utterance = new SpeechSynthesisUtterance(clean);
    utterance.rate = 0.98;
    utterance.pitch = 1.0;
    utterance.volume = 1;
    const voices = window.speechSynthesis.getVoices();
    const preferred =
      voices.find((v) => /google us english|samantha|microsoft zira|microsoft aria|female|karen|moira|tessa/i.test(v.name) && /^en/i.test(v.lang)) ||
      voices.find((v) => /^en/i.test(v.lang) && / female /i.test(` ${v.name} `)) ||
      voices.find((v) => v.lang === 'en-US') ||
      voices.find((v) => v.lang.startsWith('en'));
    if (preferred) utterance.voice = preferred;
    utterance.onstart = () => setBotSpeakingNow(true);
    utterance.onend = () => setBotSpeakingNow(false);
    utterance.onerror = () => setBotSpeakingNow(false);
    utteranceRef.current = utterance;
    window.speechSynthesis.speak(utterance);
  };

  const stopBotSpeech = () => {
    stopLocalVoice();
    setBotSpeakingNow(false);
  };

  // A TTS utterance that survives navigation used to keep talking on the
  // Dashboard. Always cancel it when this chat leaves the screen.
  useEffect(() => () => stopLocalVoice(), []);

  useEffect(() => {
    if (!voiceEnabled) stopBotSpeech();
  }, [voiceEnabled]);

  useEffect(() => {
    messagesRef.current = messages;
  }, [messages]);

  useEffect(() => {
    anamStatusRef.current = anamStatus;
  }, [anamStatus]);

  useEffect(() => {
    // A new reply takes priority over the test-voice sample.
    setTestVoiceText(null);
  }, [messages.length]);

  useEffect(() => {
    loadChatHistory();
  }, [user]);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isStreaming]);

  const deliverTask = async (task: CompanionTask) => {
    setMessages((prev) => [...prev, { role: 'assistant', content: '' }]);
    let accumulated = '';
    const stream = streamCompanionResponse(task.instruction, messagesRef.current, context, user?.id, task);

    for await (const chunk of stream) {
      accumulated += chunk;
      setMessages((prev) => {
        const updated = [...prev];
        const last = updated[updated.length - 1];
        if (last) {
          updated[updated.length - 1] = { ...last, content: accumulated };
        }
        return updated;
      });
    }
    // Speak the delivered task out loud once it is ready.
    if (voiceEnabled) speakBot(accumulated);
  };

  const taskKey = context.task ? `${context.task.type}:${context.task.title}` : null;

  useEffect(() => {
    if (!taskKey || taskDeliveredKeyRef.current === taskKey) return;
    taskDeliveredKeyRef.current = taskKey;

    const task = context.task;
    if (task) {
      void deliverTask(task);
    }
    // Deliver the active bot task once per task.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [taskKey]);

  const loadChatHistory = async () => {
    if (!user) return;
    try {
      const { data, error } = await supabase
        .from('companion_messages')
        .select('*')
        .eq('user_id', user.id)
        .order('created_at', { ascending: true })
        .limit(30);

      if (!error && data && data.length > 0) {
        setMessages(
          data.map((m) => ({
            id: m.id,
            role: m.role as 'user' | 'assistant' | 'system',
            content: m.content,
            created_at: m.created_at || undefined,
          }))
        );
      } else {
        // Initial greeting if no previous messages
        setMessages([
          {
            role: 'assistant',
            content: `Hello **${context.name || 'there'}**! I am your AI Diary & Communication Companion. I'm connected with your personal goals, daily habits, and speech reflections. How are you feeling today?`,
          },
        ]);
      }
    } catch (err) {
      console.error('Error loading chat history:', err);
    }
  };

  const handleSend = async (customText?: string) => {
    const textToSend = (customText || input).trim();
    if (!textToSend || isStreaming) return;

    setInput('');
    const newHistory: ChatMessage[] = [...messages, { role: 'user', content: textToSend }];
    setMessages(newHistory);
    setIsStreaming(true);

    // Add placeholder assistant message
    const assistantMsgIndex = newHistory.length;
    setMessages((prev) => [...prev, { role: 'assistant', content: '' }]);

    try {
      let accumulated = '';
      const stream = streamCompanionResponse(textToSend, messages, context, user?.id, context.task ?? undefined);

      for await (const chunk of stream) {
        accumulated += chunk;
        setMessages((prev) => {
          const updated = [...prev];
          if (updated[assistantMsgIndex]) {
            updated[assistantMsgIndex] = {
              ...updated[assistantMsgIndex],
              content: accumulated,
            };
          }
          return updated;
        });
      }

      // Speak the bot's reply out loud so the user can hear it.
      if (voiceEnabled) speakBot(accumulated);

      // Refresh context (habits, stats) after meaningful interaction
      onRefreshContext?.();
    } catch (err) {
      console.error('Chat error:', err);
      toast({
        title: 'Error generating response',
        description: 'Please check your connection and try again.',
        variant: 'destructive',
      });
    } finally {
      setIsStreaming(false);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleSend();
    }
  };

  const copyMessage = (text: string, index: number) => {
    navigator.clipboard.writeText(text);
    setCopiedIndex(index);
    setTimeout(() => setCopiedIndex(null), 2000);
    toast({
      title: 'Copied to clipboard',
      description: 'Reflection text copied successfully.',
    });
  };

  const saveAsMemory = async (content: string, index: number) => {
    if (!user) return;
    try {
      const title = content.slice(0, 40).replace(/[*#]/g, '').trim() || 'Key Reflection';
      const { error } = await supabase.from('reflections_memories').insert({
        user_id: user.id,
        title,
        content,
        category: 'reflection',
        tags: ['ai-companion', 'insights'],
      });

      if (error) throw error;

      setSavedIndex(index);
      setTimeout(() => setSavedIndex(null), 2500);
      toast({
        title: 'Saved to Reflections',
        description: 'This reflection is now stored in your permanent memory bank.',
      });
      onRefreshContext?.();
    } catch (err) {
      console.error('Error saving memory:', err);
      toast({
        title: 'Save failed',
        description: 'Could not save memory to Supabase.',
        variant: 'destructive',
      });
    }
  };

  const clearChat = async () => {
    if (!user) return;
    try {
      await supabase.from('companion_messages').delete().eq('user_id', user.id);
      setMessages([
        {
          role: 'assistant',
          content: `New reflection session started. What's on your mind today, **${context.name}**?`,
        },
      ]);
      toast({
        title: 'Conversation reset',
        description: 'Started a fresh reflection session.',
      });
    } catch (err) {
      console.error('Error clearing chat:', err);
    }
  };

  const latestAssistantText = stripMarkdown(
    [...messages].reverse().find((message) => message.role === 'assistant')?.content || ''
  );
  const anamSpeakText = testVoiceText ?? latestAssistantText;
  const handleTestVoice = () => {
    if (!voiceEnabled) return;
    if (anamStatusRef.current === 'ready') {
      setTestVoiceText(TEST_VOICE_TEXT);
      setAnamReplayToken((n) => n + 1);
      return;
    }
    stopBotSpeech();
    speakBot(TEST_VOICE_TEXT);
  };

  return (
    <div className="flex flex-col h-[700px] bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
      {/* Header */}
      <div className="flex items-center justify-between px-6 py-4 border-b border-gray-100 bg-gradient-to-r from-emerald-50 via-teal-50 to-emerald-50">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-emerald-500 text-white rounded-lg shadow-sm">
            <Sparkles className="h-5 w-5" />
          </div>
          <div>
            <h3 className="font-semibold text-gray-900 flex items-center gap-2">
              Reflection & AI Coach
              <span className="text-xs bg-emerald-100 text-emerald-800 font-medium px-2 py-0.5 rounded-full">
                Gemini 2.0 Flash
              </span>
            </h3>
            <p className="text-xs text-gray-500">
              Personalized with your goals, anchors, habit streaks, and speech scores
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={() => { setVoiceEnabled((v) => !v); if (voiceEnabled) stopBotSpeech(); }}
            className={`text-xs ${voiceEnabled ? 'text-emerald-700 border-emerald-300 bg-emerald-50' : 'text-gray-600 border-gray-200'}`}
            title={voiceEnabled ? 'Mute bot voice' : 'Unmute bot voice'}
          >
            {voiceEnabled ? <Volume2 className="h-3.5 w-3.5 mr-1.5" /> : <VolumeX className="h-3.5 w-3.5 mr-1.5" />}
            {voiceEnabled ? 'Voice on' : 'Voice off'}
          </Button>
          {voiceEnabled && (
            <Button
              variant="outline"
              size="sm"
              onClick={handleTestVoice}
              className="text-xs text-gray-600 border-gray-200"
              title="Hear the guide voice"
            >
              Test voice
            </Button>
          )}
          <Button
            variant="outline"
            size="sm"
            onClick={clearChat}
            className="text-gray-600 hover:text-gray-900 border-gray-200 text-xs"
          >
            <RotateCcw className="h-3.5 w-3.5 mr-1.5" />
            New Session
          </Button>
        </div>
      </div>

      {/* Quick Prompts Bar */}
      <div className="px-6 py-2.5 bg-gray-50 border-b border-gray-100 overflow-x-auto flex gap-2">
        {QUICK_PROMPTS.map((qp, idx) => {
          const Icon = qp.icon;
          return (
            <button
              key={idx}
              disabled={isStreaming}
              onClick={() => handleSend(qp.prompt)}
              className="flex-shrink-0 text-xs bg-white border border-gray-200 hover:border-emerald-300 hover:bg-emerald-50/50 text-gray-700 px-3 py-1.5 rounded-full transition-all flex items-center gap-1.5 shadow-2xs"
            >
              <Icon className="h-3.5 w-3.5 text-emerald-700" />
              <span>{qp.label}</span>
            </button>
          );
        })}
      </div>

      {/* Ananya character (contained inside CompanionChat) */}
      <div className="border-b border-[#D7E7DF] bg-[#F3F8F6] px-6 py-4">
        <AnamAvatar
          variant="panel"
          isSpeaking={botSpeakingNow || (isStreaming && messages[messages.length - 1]?.role === 'assistant')}
          taskMode={!!context.task}
          className="max-w-[360px]"
          speakText={anamSpeakText}
          speakToken={`${messages.length}:${isStreaming}:${anamReplayToken}`}
          onStatusChange={setAnamStatus}
        />
      </div>

      {/* Messages Scroll Area */}
      <div className="flex-1 overflow-y-auto p-6 space-y-5">
        {messages.map((msg, index) => {
          const isUser = msg.role === 'user';
          const lastMsg = messages[messages.length - 1];
          const botSpeaking = (isStreaming && lastMsg?.role === 'assistant') || (voiceEnabled && botSpeakingNow && lastMsg?.role === 'assistant');
          const showAnimatedAvatar = !isUser && index === messages.length - 1;
          return (
            <div
              key={index}
              className={`flex gap-3.5 ${isUser ? 'justify-end' : 'justify-start'}`}
            >
              {!isUser && (
                showAnimatedAvatar ? (
                  <AnamAvatar isSpeaking={botSpeaking} taskMode={!!context.task} size={56} />
                ) : (
                  <div className="h-8 w-8 rounded-full bg-emerald-700 text-white flex items-center justify-center flex-shrink-0 shadow-xs">
                    <Bot className="h-4 w-4" />
                  </div>
                )
              )}

              <div
                className={`max-w-[78%] rounded-2xl px-4 py-3 text-sm leading-relaxed ${
                  isUser
                    ? 'bg-emerald-600 text-white shadow-xs rounded-br-xs'
                    : 'bg-gray-100 text-gray-800 border border-gray-200/70 rounded-bl-xs'
                }`}
              >
                <div className="whitespace-pre-wrap select-text">{msg.content}</div>

                {!isUser && msg.content && (
                  <div className="flex items-center gap-2 mt-3 pt-2 border-t border-gray-200/60 text-xs text-gray-500">
                    <button
                      onClick={() => copyMessage(msg.content, index)}
                      className="hover:text-gray-800 flex items-center gap-1 transition-colors"
                    >
                      {copiedIndex === index ? (
                        <Check className="h-3.5 w-3.5 text-emerald-600" />
                      ) : (
                        <Copy className="h-3.5 w-3.5" />
                      )}
                      <span>{copiedIndex === index ? 'Copied' : 'Copy'}</span>
                    </button>

                    <button
                      onClick={() => saveAsMemory(msg.content, index)}
                      className="hover:text-emerald-700 flex items-center gap-1 ml-2 transition-colors"
                    >
                      {savedIndex === index ? (
                        <Check className="h-3.5 w-3.5 text-emerald-600" />
                      ) : (
                        <Bookmark className="h-3.5 w-3.5" />
                      )}
                      <span>{savedIndex === index ? 'Saved Memory' : 'Pin to Memories'}</span>
                    </button>
                  </div>
                )}
              </div>

              {isUser && (
                <div className="h-8 w-8 rounded-full bg-gray-200 text-gray-700 flex items-center justify-center flex-shrink-0">
                  <User className="h-4 w-4" />
                </div>
              )}
            </div>
          );
        })}

        {isStreaming && messages[messages.length - 1]?.role !== 'assistant' && (
          <div className="flex gap-3 justify-start items-center text-gray-500 text-xs">
            <div className="h-8 w-8 rounded-full bg-emerald-600 text-white flex items-center justify-center">
              <Loader2 className="h-4 w-4 animate-spin" />
            </div>
            <span>AI Companion is reflecting...</span>
          </div>
        )}

        <div ref={messagesEndRef} />
      </div>

      {/* Input Form */}
      <div className="p-4 border-t border-gray-100 bg-white">
        <div className="relative flex items-end gap-2">
          <Textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={handleKeyDown}
            placeholder="Share a reflection, ask for speaking coaching, or check habit progress... (Shift + Enter for newline)"
            rows={2}
            className="resize-none pr-12 text-sm bg-gray-50 border-gray-200 focus:bg-white focus:border-emerald-500 rounded-xl"
            disabled={isStreaming}
          />
          <Button
            size="icon"
            disabled={!input.trim() || isStreaming}
            onClick={() => handleSend()}
            aria-label="Send message"
            className="bg-emerald-600 hover:bg-emerald-700 text-white rounded-xl h-10 w-10 flex-shrink-0 shadow-xs"
          >
            {isStreaming ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <Send className="h-4 w-4" />
            )}
          </Button>
        </div>
        <p className="text-[11px] text-gray-400 mt-2 text-center">
          Encrypted & securely synced with your Supabase profile and speech reflections.
        </p>
      </div>
    </div>
  );
}
