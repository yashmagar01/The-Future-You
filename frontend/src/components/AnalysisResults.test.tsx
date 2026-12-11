import { describe, expect, it, vi, beforeAll } from 'vitest';
import { render, screen } from '@testing-library/react';
import AnalysisResults from './AnalysisResults';

vi.mock('canvas-confetti', () => ({ default: vi.fn() }));

beforeAll(() => {
  if (typeof globalThis.ResizeObserver === 'undefined') {
    globalThis.ResizeObserver = class {
      observe() {}
      unobserve() {}
      disconnect() {}
    };
  }
});

describe('AnalysisResults unavailable-metric integrity', () => {
  it('never shows NaN% VERIFIED or 0 scores when modalities are unavailable', () => {
    render(
      <AnalysisResults
        analysis={{
          overall_score: 79,
          metrics: {
            clarity: { score: null, wpm: 0, filler_word_count: 0 },
            pacing: { score: null, feedback: 'Unavailable', words_per_minute: 0 },
            posture: { score: null, available: false, details: null },
            sentiment: { score: 'Unavailable', confidence_level: 'Unavailable', emotions: [] },
            structure_score: null,
          },
          advanced_metrics: {
            coherence: {
              flow_score: 0,
              coherence_timeline: [],
              sentence_count: 0,
              error: 'No transcript',
            },
            fusion: {
              error: 'Insufficient modalities for fusion',
            },
          },
          transcript_summary: '',
        }}
      />
    );

    expect(screen.queryByText(/NaN%/i)).toBeNull();
    expect(screen.queryByText(/VERIFIED/i)).toBeNull();
    expect(screen.queryByText(/adjacent cosine overlap/i)).toBeNull();
    expect(screen.getAllByText('unavailable').length).toBeGreaterThanOrEqual(3);
  });

  it('keeps Thought Structure unavailable when structure_score is null even with experimental coherence', () => {
    render(
      <AnalysisResults
        analysis={{
          overall_score: 84,
          metrics: {
            clarity: { score: 86, wpm: 144, filler_word_count: 1 },
            pacing: { score: null, available: false, feedback: 'Insufficient observations', words_per_minute: 120 },
            posture: { score: 85, available: true, details: { visibility_score: 95 } },
            sentiment: { score: 'Joy', confidence_level: '91%', emotions: [{ label: 'joy', confidence: 91 }] },
            structure_score: null,
          },
          advanced_metrics: {
            coherence: {
              flow_score: 0.34,
              coherence_timeline: [0.34],
              sentence_count: 2,
            },
            fusion: {
              incongruence_index: 0.04,
              authenticity_warning: false,
              normalized_scores: {
                pitch_stability: 0.82,
                voice_quality: 0.78,
                text_sentiment: 0.85,
                body_openness: 0.84,
              },
            },
          },
          transcript_summary: 'First clear sentence. Second connected point.',
        }}
      />
    );

    expect(screen.getByText(/Sentence Similarity \(Experimental\)/i)).toBeInTheDocument();
    expect(screen.getByText(/adjacent cosine overlap \(not a validated structure score\)/i)).toBeInTheDocument();
    expect(screen.getByText('0.34')).toBeInTheDocument();
    expect(screen.getByText('Insufficient observations')).toBeInTheDocument();
    expect(screen.getByText(/Validated structure analysis is not available/i)).toBeInTheDocument();
    expect(screen.queryByText('34')).toBeNull();
  });

  it('distinguishes genuine historical structure_score 0 from unavailable', () => {
    render(
      <AnalysisResults
        analysis={{
          overall_score: 70,
          metrics: {
            clarity: { score: 80, wpm: 140, filler_word_count: 0 },
            pacing: { score: 75, feedback: 'Perfect', words_per_minute: 140 },
            posture: { score: 80, available: true },
            sentiment: { score: 'Neutral', emotions: [] },
            structure_score: 0,
          },
          transcript_summary: 'Sample one. Sample two.',
        }}
      />
    );

    expect(screen.getByText('Rambling')).toBeInTheDocument();
    expect(screen.queryByText(/Validated structure analysis is not available/i)).toBeNull();
  });

  it('renders genuine Phase 2 coherence and fusion cards when valid outputs exist', () => {
    render(
      <AnalysisResults
        analysis={{
          overall_score: 84,
          metrics: {
            clarity: { score: 86, wpm: 144, filler_word_count: 1 },
            pacing: { score: 82, feedback: 'Perfect', words_per_minute: 144 },
            posture: { score: 85, available: true, details: { visibility_score: 95 } },
            sentiment: { score: 'Joy', confidence_level: '91%', emotions: [{ label: 'joy', confidence: 91 }] },
            structure_score: 88,
          },
          advanced_metrics: {
            coherence: {
              flow_score: 0.88,
              coherence_timeline: [0.85, 0.91],
              sentence_count: 3,
            },
            fusion: {
              incongruence_index: 0.04,
              authenticity_warning: false,
              normalized_scores: {
                pitch_stability: 0.82,
                voice_quality: 0.78,
                text_sentiment: 0.85,
                body_openness: 0.84,
              },
            },
          },
          transcript_summary: 'First clear sentence. Second connected point. Third closing summary.',
        }}
      />
    );

    expect(screen.getByText(/Authenticity Check/i)).toBeInTheDocument();
    expect(screen.getByText(/VERIFIED/i)).toBeInTheDocument();
    expect(screen.getByText(/adjacent cosine overlap/i)).toBeInTheDocument();
  });
});
