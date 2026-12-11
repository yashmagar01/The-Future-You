import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { VideoRecorder } from './VideoRecorder';

vi.mock('@/hooks/use-toast', () => ({
  useToast: () => ({ toast: vi.fn() }),
}));

vi.mock('@/hooks/usePoseDetection', () => ({
  usePoseDetection: () => ({
    isLoading: false,
    error: null,
    poseData: null,
    startPoseDetection: vi.fn(),
    stopPoseDetection: vi.fn(),
  }),
}));

vi.mock('@/utils/poseAnalysis', () => ({
  analyzePosture: vi.fn(),
}));

describe('VideoRecorder object URL lifecycle', () => {
  let recorderInstances: Array<{
    start: ReturnType<typeof vi.fn>;
    stop: ReturnType<typeof vi.fn>;
    pause: ReturnType<typeof vi.fn>;
    resume: ReturnType<typeof vi.fn>;
    ondataavailable: ((e: { data: Blob }) => void) | null;
    onstop: (() => void) | null;
  }>;
  let createObjectURLSpy: ReturnType<typeof vi.fn>;
  let revokeObjectURLSpy: ReturnType<typeof vi.fn>;
  let nextUrlId: number;

  beforeEach(() => {
    vi.useFakeTimers();
    recorderInstances = [];
    nextUrlId = 1;

    createObjectURLSpy = vi.fn(() => `blob:http://localhost/rec-${nextUrlId++}`);
    revokeObjectURLSpy = vi.fn();
    Object.defineProperty(URL, 'createObjectURL', { configurable: true, writable: true, value: createObjectURLSpy });
    Object.defineProperty(URL, 'revokeObjectURL', { configurable: true, writable: true, value: revokeObjectURLSpy });

    vi.stubGlobal(
      'ResizeObserver',
      class {
        observe() {}
        unobserve() {}
        disconnect() {}
      }
    );

    const fakeStream = {
      getTracks: () => [{ stop: vi.fn() }],
    } as unknown as MediaStream;

    vi.stubGlobal('navigator', {
      ...navigator,
      mediaDevices: {
        getUserMedia: vi.fn().mockResolvedValue(fakeStream),
      },
    });

    vi.stubGlobal(
      'AudioContext',
      class {
        createAnalyser() {
          return { fftSize: 256, frequencyBinCount: 16, getByteFrequencyData: vi.fn() };
        }
        createMediaStreamSource() {
          return { connect: vi.fn() };
        }
        close = vi.fn();
      }
    );

    class FakeMediaRecorder {
      static isTypeSupported = () => true;
      start = vi.fn();
      pause = vi.fn();
      resume = vi.fn();
      ondataavailable: ((e: { data: Blob }) => void) | null = null;
      onstop: (() => void) | null = null;
      stop = vi.fn(() => {
        this.ondataavailable?.({ data: new Blob(['chunk-data'], { type: 'video/webm' }) });
        this.onstop?.();
      });
      constructor() {
        recorderInstances.push(this);
      }
    }
    vi.stubGlobal('MediaRecorder', FakeMediaRecorder);

    vi.spyOn(HTMLMediaElement.prototype, 'play').mockResolvedValue(undefined);
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  async function recordAndEnterReview() {
    const enableBtn = screen.getByRole('button', { name: /Enable camera access/i });
    await act(async () => {
      fireEvent.click(enableBtn);
      await Promise.resolve();
    });

    const startBtn = screen.getByRole('button', { name: /Start recording video/i });
    act(() => {
      fireEvent.click(startBtn);
      vi.advanceTimersByTime(3000);
    });

    const stopBtn = screen.getByRole('button', { name: /Stop recording/i });
    act(() => {
      fireEvent.click(stopBtn);
    });
  }

  it('creates one object URL per blob, reuses it across repeated renders, and keeps preview active before saving', async () => {
    const onComplete = vi.fn();
    const { rerender } = render(
      <VideoRecorder onRecordingComplete={onComplete} onUploadFile={vi.fn()} />
    );

    await recordAndEnterReview();

    expect(createObjectURLSpy).toHaveBeenCalledTimes(1);
    const reviewVideo = screen.getByLabelText('Recording review') as HTMLVideoElement;
    expect(reviewVideo.getAttribute('src')).toBe('blob:http://localhost/rec-1');

    // Re-rendering with updated props must reuse the same object URL rather than allocating a new one
    rerender(
      <VideoRecorder onRecordingComplete={onComplete} onUploadFile={vi.fn()} maxDuration={300}>
        <span>Extra render trigger</span>
      </VideoRecorder>
    );
    expect(createObjectURLSpy).toHaveBeenCalledTimes(1);
    expect(revokeObjectURLSpy).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Recording review').getAttribute('src')).toBe('blob:http://localhost/rec-1');

    fireEvent.click(screen.getByRole('button', { name: /Save Recording/i }));
    expect(onComplete).toHaveBeenCalledTimes(1);
    expect(onComplete.mock.calls[0][0]).toBeInstanceOf(Blob);
  });

  it('revokes object URL on discard and when replaced by a subsequent recording', async () => {
    render(<VideoRecorder onRecordingComplete={vi.fn()} onUploadFile={vi.fn()} />);

    await recordAndEnterReview();
    expect(createObjectURLSpy).toHaveBeenCalledTimes(1);
    expect(revokeObjectURLSpy).not.toHaveBeenCalled();

    // Discarding immediately revokes the preview URL and returns to camera preview
    fireEvent.click(screen.getByRole('button', { name: /Retake/i }));
    expect(revokeObjectURLSpy).toHaveBeenCalledWith('blob:http://localhost/rec-1');
    expect(screen.queryByLabelText('Recording review')).not.toBeInTheDocument();

    // Recording a replacement blob creates a fresh object URL cleanly
    const startBtn = screen.getByRole('button', { name: /Start recording video/i });
    act(() => {
      fireEvent.click(startBtn);
      vi.advanceTimersByTime(3000);
    });
    act(() => {
      fireEvent.click(screen.getByRole('button', { name: /Stop recording/i }));
    });

    expect(createObjectURLSpy).toHaveBeenCalledTimes(2);
    expect(screen.getByLabelText('Recording review').getAttribute('src')).toBe('blob:http://localhost/rec-2');
  });

  it('revokes the active object URL when unmounting during review', async () => {
    const { unmount } = render(
      <VideoRecorder onRecordingComplete={vi.fn()} onUploadFile={vi.fn()} />
    );

    await recordAndEnterReview();
    expect(createObjectURLSpy).toHaveBeenCalledTimes(1);
    expect(revokeObjectURLSpy).not.toHaveBeenCalled();

    unmount();
    expect(revokeObjectURLSpy).toHaveBeenCalledWith('blob:http://localhost/rec-1');
  });
});
