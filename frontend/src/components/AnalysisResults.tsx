import React, { useState, useEffect, useRef } from 'react';
import { CheckCircle, AlertCircle, Mic, Activity, User, FileText, Zap, TrendingUp, TrendingDown, Play, Pause, Volume2, Maximize2 } from 'lucide-react';
import PacingGraph from './PacingGraph';
import StructureAnalysis from './StructureAnalysis';
import MetricCard, { DetailItem } from './MetricCard';
import ConfidenceGauge from './ConfidenceGauge';
import SentimentGraph from './SentimentGraph';
import AICoach from './AICoach';
import confetti from 'canvas-confetti';
import CoherenceGraph from './CoherenceGraph';
import AuthenticityStatus from './AuthenticityStatus';
import ConfidenceWave from './ConfidenceWave';

// --- Types based on the "Golden JSON" Schema ---

interface ClarityMetrics {
  score: number | null;
  wpm: number;
  filler_word_count: number;
  filler_words_detected?: string[];
}

interface PacingMetrics {
  score: number | null;
  available?: boolean;
  reliable_bucket_count?: number | null;
  wpm_std_dev?: number | null;
  feedback: string;
  words_per_minute?: number;
}

interface SentimentMetrics {
  score: string; // e.g., "Positive", "Confident", "Joy"
  confidence_level?: string;
  structure_score?: number | null;
  experimental_coherence_score?: number | null;
  emotions?: { label: string; confidence: number }[];
}

interface PostureDetails {
  alignment_score?: number | null;
  centering_score?: number | null;
  visibility_score?: number | null;
  posture_ratio?: number | null;
}

interface PostureMetrics {
  score: number | null;
  available?: boolean;
  issues_detected?: string[];
  details?: PostureDetails | null;
}

export interface TimelinePoint {
  time: string;
  duration_seconds?: number;
  wpm?: number | null;
  wpm_reliable?: boolean;
  wpm_unavailable_reason?: string;
  rms?: number;
  posture?: string;
}

export interface AnalysisMetrics {
  clarity: ClarityMetrics;
  pacing?: PacingMetrics;
  sentiment?: SentimentMetrics;
  posture?: PostureMetrics;
  structure_score?: number | null;
  timeline?: TimelinePoint[];
}

export interface AdvancedMetrics {
  vocal?: {
    pitch_mean?: number;
    pitch_var?: number;
    hnr_mean?: number;
  };
  kinematic?: {
    posture_index?: number;
    stability_score?: number;
  };
  coherence?: {
    flow_score?: number;
    coherence_timeline?: number[];
    sentence_count?: number;
    error?: string;
    note?: string;
  };
  fusion?: {
    incongruence_index?: number;
    congruence_score?: number;
    authenticity_warning?: boolean;
    error?: string;
    note?: string;
    normalized_scores?: {
      pitch_stability: number;
      voice_quality: number;
      text_sentiment: number;
      body_openness: number;
    };
  };
  audio?: {
    pitch_timeline?: number[];
  };
  video?: {
    gesture_timeline?: number[];
  };
}

export interface AnalysisData {
  video_id?: string;
  created_at?: string;
  overall_score: number | null;
  metrics: AnalysisMetrics;
  advanced_metrics?: AdvancedMetrics;
  strengths?: string[];
  improvements?: string[];
  transcript_summary?: string;
}

export interface ActionItem {
  id: string;
  text: string;
  timestamp: number | null;
  completed: boolean;
}

export interface SentimentCurvePoint {
  time: string;
  score: number;
  label: string;
  phrase?: string;
}

export function buildSentimentSeries(
  metrics?: AnalysisMetrics & { sentiment?: SentimentMetrics & { timeline?: SentimentCurvePoint[] } },
  _advanced?: AdvancedMetrics
): SentimentCurvePoint[] {
  // Only return a curve when genuine time-series sentiment/emotion points exist;
  // do not disguise coherence or microphone loudness as emotional tone over time.
  const sentimentTimeline = metrics?.sentiment?.timeline;
  if (Array.isArray(sentimentTimeline) && sentimentTimeline.length > 0) {
    return sentimentTimeline;
  }

  return [];
}

export function buildActionItems(
  metrics?: AnalysisMetrics,
  improvements?: string[]
): ActionItem[] {
  const items: ActionItem[] = [];

  if (Array.isArray(improvements) && improvements.length > 0) {
    improvements.slice(0, 3).forEach((text, idx) => {
      items.push({
        id: String(idx + 1),
        text,
        timestamp: null,
        completed: false,
      });
    });
    return items;
  }

  const fillerCount = metrics?.clarity?.filler_word_count ?? 0;
  const wpm = metrics?.clarity?.wpm ?? 0;

  if (fillerCount > 0) {
    items.push({
      id: '1',
      text: `Reduce filler words (${fillerCount} detected) by pausing briefly before key points.`,
      timestamp: null,
      completed: false,
    });
  }
  if (wpm > 165) {
    items.push({
      id: String(items.length + 1),
      text: `Slow down slightly from ${wpm} WPM toward the 130-160 WPM target range.`,
      timestamp: null,
      completed: false,
    });
  } else if (wpm > 0 && wpm < 115) {
    items.push({
      id: String(items.length + 1),
      text: `Pick up speaking pace slightly from ${wpm} WPM to maintain momentum.`,
      timestamp: null,
      completed: false,
    });
  }

  if (metrics?.posture?.available && (metrics.posture.score ?? 100) < 70) {
    items.push({
      id: String(items.length + 1),
      text: 'Keep shoulders level and stay centered within the camera frame.',
      timestamp: null,
      completed: false,
    });
  }

  if (items.length === 0) {
    items.push({
      id: '1',
      text: 'Delivery metrics are in a solid range—keep practicing longer reflections to build consistency.',
      timestamp: null,
      completed: true,
    });
  }

  return items.slice(0, 3);
}

interface AnalysisResultsProps {
  analysis?: AnalysisData | null;
  onSeek?: (time: number) => void;
  videoNode?: React.ReactNode;
  transcriptNode?: React.ReactNode;
}

// --- Helper Functions ---

const getScoreColor = (score: number) => {
  if (score >= 80) return "text-green-500";
  if (score >= 50) return "text-yellow-500";
  return "text-red-500";
};

// Helper to determine status for MetricCard
const getMetricStatus = (score: number): 'excellent' | 'good' | 'average' | 'needs-work' => {
  if (score >= 80) return 'excellent';
  if (score >= 70) return 'good';
  if (score >= 60) return 'average';
  if (score >= 60) return 'average';
  return 'needs-work';
};

// Helper: Generate Coach Advice based on metrics
const getCoachAdvice = (metrics: AnalysisMetrics, advanced?: AdvancedMetrics): string[] => {
  const advice: string[] = [];

  // 1. Incongruence / Authenticity
  if (
    advanced?.fusion &&
    !advanced.fusion.error &&
    !advanced.fusion.note &&
    typeof advanced.fusion.incongruence_index === 'number'
  ) {
    if (advanced.fusion.authenticity_warning) {
      advice.push("We detected a mismatch between your tone and your words. Try to align your facial expressions with your message.");
    } else if (advanced.fusion.incongruence_index < 0.05) {
      advice.push("Your delivery was incredibly authentic! Your voice, body, and words were perfectly aligned.");
    }
  }

  // 2. Coherence / Logic Flow
  if (
    advanced?.coherence &&
    !advanced.coherence.error &&
    !advanced.coherence.note &&
    typeof advanced.coherence.flow_score === 'number' &&
    (advanced.coherence.coherence_timeline?.length ?? 0) > 0
  ) {
    const score = advanced.coherence.flow_score;
    if (score > 0.8) {
      advice.push("Your logical flow was excellent. Ideas connected smoothly from one to the next.");
    } else if (score < 0.4) {
      advice.push("The logical connection between sentences seemed a bit loose. Try using more transition words.");
    }
  }

  // 3. Clarity & Pacing
  if (metrics.clarity?.score != null && metrics.clarity.score > 90) {
    advice.push("Crystal clear delivery! You minimized filler words effectively.");
  } else if ((metrics.clarity?.filler_word_count ?? 0) > 5) {
    advice.push(`We caught a few filler words (${metrics.clarity.filler_word_count}). Pausing is better than saying 'um'.`);
  }

  if (metrics.pacing?.score != null && metrics.pacing.score < 60) {
    advice.push(metrics.pacing.feedback || "Watch your pacing. Try to keep a steady rhythm.");
  }

  // Fallback defaults if analysis is sparse
  if (advice.length === 0) {
    advice.push("Keep practicing short, focused sessions to strengthen vocal clarity.");
    advice.push("Pause briefly before key points to maintain steady pacing.");
    advice.push("Vary your pitch and vocal energy to keep listeners engaged.");
  }

  return advice.slice(0, 4); // Return top 4 tips
};

const AnalysisResults: React.FC<AnalysisResultsProps> = ({ analysis, onSeek, videoNode, transcriptNode }) => {
  const confettiTriggered = useRef(false);
  const overall_score = analysis?.overall_score ?? null;

  // Trigger confetti for high scores
  useEffect(() => {
    if (analysis && overall_score != null && overall_score >= 80 && !confettiTriggered.current) {
      confetti({
        particleCount: 150,
        spread: 70,
        origin: { y: 0.6 },
        colors: ['#10b981', '#3b82f6', '#8b5cf6'],
        ticks: 300,
      });
      confettiTriggered.current = true;
    }
  }, [analysis, overall_score]);

  if (!analysis) {
    return (
      <div className="rounded-[20px] border border-border bg-card p-8 text-center text-muted-foreground">
        Analysis metrics are not available yet for this recording.
      </div>
    );
  }

  const { metrics, advanced_metrics, transcript_summary, improvements } = analysis;
  const sentimentSeries = buildSentimentSeries(metrics, advanced_metrics);
  const takeaways = getCoachAdvice(metrics, advanced_metrics);
  const actionItems = buildActionItems(metrics, improvements);

  const hasRealCoherence = Boolean(
    advanced_metrics?.coherence &&
    !advanced_metrics.coherence.error &&
    !advanced_metrics.coherence.note &&
    typeof advanced_metrics.coherence.flow_score === 'number' &&
    Array.isArray(advanced_metrics.coherence.coherence_timeline) &&
    advanced_metrics.coherence.coherence_timeline.length > 0
  );
  const hasRealFusion = Boolean(
    advanced_metrics?.fusion &&
    !advanced_metrics.fusion.error &&
    !advanced_metrics.fusion.note &&
    typeof advanced_metrics.fusion.incongruence_index === 'number'
  );
  const clarityScore = metrics.clarity?.score ?? null;
  const pacingAvailable = metrics.pacing?.available !== false && metrics.pacing?.score != null;
  const pacingScore = pacingAvailable ? (metrics.pacing?.score ?? null) : null;
  const postureAvailable = metrics.posture?.available !== false && metrics.posture?.score != null;
  const postureScore = postureAvailable ? (metrics.posture?.score ?? null) : null;
  const visibilityScore = metrics.posture?.details?.visibility_score;
  const paceSummary = !pacingAvailable
    ? (metrics.pacing?.feedback || 'Insufficient observations')
    : (metrics.pacing?.feedback || (metrics.clarity?.wpm ? `${metrics.clarity.wpm} WPM` : 'Unavailable'));

  const cleanTranscript = (transcript_summary || '').trim();
  const sentenceList = cleanTranscript ? (cleanTranscript.match(/[^.!?]+[.!?]+/g) || [cleanTranscript]) : [];
  const totalWords = cleanTranscript ? cleanTranscript.split(/\s+/).filter(Boolean).length : 0;
  const avgSentenceLength = sentenceList.length > 0 && totalWords > 0
    ? Math.round(totalWords / sentenceList.length)
    : undefined;
  // Do not coerce unvalidated experimental sentence-similarity into a validated structure score.
  const resolvedStructureScore =
    metrics.structure_score ??
    metrics.sentiment?.structure_score ??
    null;

  return (
    <div className="space-y-7 animate-in fade-in duration-500 font-sans tracking-tight">
      
      {/* SECTION 1: HERO (Video | Confidence | Takeaways) */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
        
        {/* Left: Video Player */}
        <div className="col-span-1 h-full">
          {videoNode}
        </div>

        {/* Center: Confidence Score */}
        <div className="col-span-1">
          <ConfidenceGauge score={overall_score} />
        </div>

        {/* Right: Key Takeaways */}
        <div className="col-span-1 border border-[#E8F0EC] shadow-sm rounded-[20px] bg-white p-5 lg:p-6 h-full">
          <h3 className="font-bold text-gray-900 mb-5 flex items-center gap-2 text-lg">
            <div className="w-8 h-8 rounded-full bg-[#EAF8F2] flex items-center justify-center">
              <Zap className="w-4 h-4 text-[#16C784]" />
            </div>
            Key Takeaways
          </h3>
          <ul className="space-y-3">
            {takeaways.map((takeaway, idx) => (
              <li key={idx} className="flex gap-3 text-[15px] font-medium text-gray-700 bg-gray-50/50 p-3 rounded-xl border border-gray-100 items-start">
                <span className="text-[#16C784] font-black mt-0.5">•</span>
                <span className="leading-snug">{takeaway}</span>
              </li>
            ))}
          </ul>
        </div>
      </div>

      {/* SECTION 1.5: ADVANCED INSIGHTS (Phase 2 & 3 extensions) */}
      {(hasRealCoherence || hasRealFusion) && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          {hasRealCoherence && advanced_metrics?.coherence && (
            <div className="h-[250px] bg-white rounded-[20px] border border-[#E8F0EC] shadow-sm overflow-hidden">
               <CoherenceGraph 
                  timeline={advanced_metrics.coherence.coherence_timeline!} 
                  averageScore={advanced_metrics.coherence.flow_score!}
               />
            </div>
          )}
          {hasRealFusion && advanced_metrics?.fusion && (
             <div className="h-[250px] bg-white rounded-[20px] border border-[#E8F0EC] shadow-sm overflow-hidden">
                <AuthenticityStatus 
                  incongruenceIndex={advanced_metrics.fusion.incongruence_index!}
                  hasWarning={Boolean(advanced_metrics.fusion.authenticity_warning)}
                  breakdown={advanced_metrics.fusion.normalized_scores}
                />
             </div>
          )}
        </div>
      )}

      {/* SECTION 2: CORE METRICS */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-5">
        <MetricCard
          icon={<Mic className="w-5 h-5 text-[#7C6BFF]" />}
          title="Clarity"
          score={clarityScore}
          status={clarityScore != null ? getMetricStatus(clarityScore) : 'average'}
          details={[
            { label: 'WPM', value: metrics.clarity?.wpm ?? 0, unit: 'wpm' },
            { label: 'Fillers', value: metrics.clarity?.filler_word_count ?? 0, good: (metrics.clarity?.filler_word_count ?? 0) < 5 }
          ]}
        />
        <MetricCard
          icon={<Activity className="w-5 h-5 text-blue-500" />}
          title="Pacing"
          score={pacingScore}
          status={pacingScore != null ? getMetricStatus(pacingScore) : 'average'}
          details={[
            { label: 'Pace', value: paceSummary, good: pacingScore != null && pacingScore >= 70 },
          ]}
        />
        <MetricCard
          icon={<User className="w-5 h-5 text-amber-500" />}
          title="Posture"
          score={postureScore}
          status={postureScore != null ? getMetricStatus(postureScore) : 'average'}
          details={[
            {
              label: 'Framing',
              value: postureAvailable
                ? (visibilityScore != null ? `${Math.round(visibilityScore)}% visible` : 'Tracked')
                : 'Unavailable',
              good: postureAvailable && (postureScore ?? 0) >= 70,
            },
          ]}
        />
      </div>

      {/* SECTION 3: SENTIMENT & TRANSCRIPT (45/55 split) */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <div className="lg:col-span-5 flex flex-col h-[500px]">
          {transcriptNode}
        </div>
        <div className="lg:col-span-7 bg-white rounded-[20px] border border-[#E8F0EC] shadow-sm h-[500px]">
          <SentimentGraph 
            data={sentimentSeries} 
            dominantEmotion={metrics.sentiment?.score || 'Neutral'}
            emotions={metrics.sentiment?.emotions || []}
          />
        </div>
      </div>

      {/* SECTION 4: THOUGHT STRUCTURE */}
      <div className="w-full bg-white rounded-[20px] border border-[#E8F0EC] shadow-sm">
        <StructureAnalysis
          score={resolvedStructureScore}
          details={{
            sentenceLength: avgSentenceLength,
            fillerPhrases: metrics.clarity?.filler_word_count,
          }}
        />
      </div>

      {/* SECTION 5: ACTIONABLE FIXES */}
      <div className="bg-[#FAFBFA] rounded-[20px] border border-[#E8F0EC] shadow-sm p-6 lg:p-8">
        <div className="flex items-center justify-between mb-6">
          <h3 className="font-bold text-gray-900 flex items-center gap-3 text-[22px]">
            <div className="bg-[#FEF2F2] p-2 rounded-xl">
              <Zap className="w-5 h-5 text-[#EF4444]" />
            </div>
            Actionable Fixes
          </h3>
          <span className="text-[13px] text-[#EF4444] font-bold bg-white px-3 py-1.5 rounded-full border border-red-100 shadow-sm transition-all duration-200 uppercase tracking-widest">
            {actionItems.filter(i => !i.completed).length} Priority
          </span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
          {actionItems.map((item) => (
            <div 
              key={item.id} 
              className="group bg-white border border-[#E8F0EC] shadow-sm hover:shadow-md transition-all duration-200 rounded-[20px] p-5 lg:p-6 flex flex-col justify-between"
            >
              <div>
                <div className="flex items-start justify-between mb-4">
                  <span className={`text-[12px] font-bold uppercase tracking-wider px-2.5 py-1 rounded-md ${
                    item.completed ? 'text-[#16C784] bg-[#EAF8F2]' : 'text-[#EF4444] bg-[#FEF2F2]'
                  }`}>
                    Fix #{item.id}
                  </span>
                  {item.completed ? (
                    <CheckCircle className="w-5 h-5 text-[#16C784]" />
                  ) : (
                    <AlertCircle className="w-5 h-5 text-[#EF4444]" />
                  )}
                </div>
                <p className="text-[#111827] font-medium text-[15px] leading-relaxed mb-6">
                  {item.text}
                </p>
              </div>
              
              {item.timestamp != null && onSeek && (
                <button
                  onClick={() => onSeek(item.timestamp!)}
                  className={`w-full flex items-center justify-center gap-2 text-[14px] font-semibold py-3 rounded-xl transition-colors ${
                    item.completed 
                      ? 'text-[#16C784] bg-[#EAF8F2] hover:bg-[#D4F1E4]' 
                      : 'text-white bg-[#EF4444] hover:bg-red-600 shadow-sm'
                  }`}
                >
                  <Play className="w-4 h-4 fill-current" />
                  Jump to {Math.floor(item.timestamp / 60)}:{(item.timestamp % 60).toString().padStart(2, '0')}
                </button>
              )}
            </div>
          ))}
        </div>
      </div>

    </div>
  );
};

export default AnalysisResults;
