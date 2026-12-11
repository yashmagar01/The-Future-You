import React from 'react';
import { describe, it, expect } from 'vitest';
import { render } from '@testing-library/react';
import ExportReport from './ExportReport';

const props = {
  analysis: {
    overall_score: 79,
    metrics: {
      clarity: { score: 45 },
      pacing: { score: 60 },
      posture: { score: 93 },
      sentiment: { score: 'Joy' },
      structure_score: 70,
    },
  },
  takeaways: ['Keep practicing daily.', 'Slow down on key lists.'],
  transcript: [{ time: 18, text: 'It tells me that you and I have something in common.' }],
  recordingTitle: 'Talking Head Sample .webm',
  recordingDate: new Date('2026-09-25T21:59:00').toISOString(),
  recordingDuration: 90,
  actionItems: [{ id: '1', text: 'Pause instead of filler words.', timestamp: 35, completed: false }],
  sentimentData: [{ time: '0:00', score: 30, label: 'Neutral' }],
};

describe('ExportReport', () => {
  it('renders capturable PNG/PDF templates with real content', () => {
    const pngRef = React.createRef<HTMLDivElement>();
    const pdfRef = React.createRef<HTMLDivElement>();
    render(<ExportReport {...props} pngRef={pngRef} pdfRef={pdfRef} />);

    // Content must exist — an empty template exports a blank page
    expect(pngRef.current?.textContent).toContain('79');
    expect(pngRef.current?.textContent).toContain('Key Takeaways');
    expect(pdfRef.current?.textContent).toContain('Talking Head Sample .webm');
    expect(pdfRef.current?.querySelectorAll('[data-pdf-page]').length).toBe(6);
  });

  it('keeps templates in-viewport so html2canvas can capture them', () => {
    const pngRef = React.createRef<HTMLDivElement>();
    const pdfRef = React.createRef<HTMLDivElement>();
    const { container } = render(<ExportReport {...props} pngRef={pngRef} pdfRef={pdfRef} />);

    // Regression: left:-9999 off-viewport wrappers capture as blank white pages
    const wrapper = container.firstElementChild as HTMLElement;
    expect(wrapper.style.left).not.toBe('-9999px');
    expect(wrapper.style.top).not.toBe('-9999px');
    expect(wrapper.style.left).not.toBe('-9999');
    expect(wrapper.style.top).not.toBe('-9999');
    // Template keeps real dimensions for the capture
    expect((pngRef.current as HTMLElement).style.width).toBe('1080px');
  });

  it('does not invent 0:00, eye contact, or 0/100 when posture, structure, and timestamps are unavailable', () => {
    const pngRef = React.createRef<HTMLDivElement>();
    const pdfRef = React.createRef<HTMLDivElement>();
    render(
      <ExportReport
        {...props}
        analysis={{
          overall_score: 74,
          metrics: {
            clarity: { score: 80, wpm: 138, filler_word_count: 5 },
            pacing: { score: null, available: false, feedback: 'Insufficient observations' },
            posture: { score: null, available: false },
            sentiment: { score: 'Optimism' },
            structure_score: null,
          },
        }}
        actionItems={[{ id: '1', text: 'Reduce filler words.', timestamp: null, completed: false }]}
        sentimentData={[]}
        pngRef={pngRef}
        pdfRef={pdfRef}
      />
    );

    const pdfText = pdfRef.current?.textContent || '';
    expect(pdfText).not.toContain('0:00');
    expect(pdfText).not.toContain('Eye contact');
    expect(pdfText).not.toContain('Zero Fillers');
    expect(pdfText).toContain('Thought Structure · Unavailable');
    expect(pdfText).toContain('Pacing · Unavailable');
  });
});
