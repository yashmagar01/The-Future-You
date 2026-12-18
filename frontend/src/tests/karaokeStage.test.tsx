import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { KaraokeStage, LINE_SECONDS } from '@/components/play/MiniGames';

describe('KaraokeStage timer behavior', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-18T12:00:00.000Z'));
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('uses seconds in milliseconds instead of 6ms and skips only after LINE_SECONDS * 1000', () => {
    const onFinish = vi.fn();
    render(<KaraokeStage phrases={['Line one', 'Line two']} onFinish={onFinish} />);

    expect(screen.getByText('0/2')).toBeInTheDocument();

    act(() => {
      vi.advanceTimersByTime(6);
    });
    expect(screen.getByText('0/2')).toBeInTheDocument();

    act(() => {
      vi.advanceTimersByTime(LINE_SECONDS * 1000 - 7);
    });
    expect(screen.getByText('0/2')).toBeInTheDocument();

    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(screen.getByText('1/2')).toBeInTheDocument();
    expect(screen.getByLabelText('2 lives')).toBeInTheDocument();
  });

  it('cancels the active timer when advancing manually and prevents duplicate finish callbacks', () => {
    const onFinish = vi.fn();
    render(<KaraokeStage phrases={['Line one', 'Line two']} onFinish={onFinish} />);

    act(() => {
      vi.advanceTimersByTime(3000);
    });
    fireEvent.click(screen.getByRole('button', { name: /nailed it/i }));
    expect(screen.getByText('1/2')).toBeInTheDocument();

    // Advancing the remaining 3000ms from line 1 must not skip line 2.
    act(() => {
      vi.advanceTimersByTime(3000);
    });
    expect(screen.getByText('1/2')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /nailed it/i }));
    expect(screen.getByText('2/2')).toBeInTheDocument();

    const finishBtn = screen.getByRole('button', { name: /boss cleared/i });
    fireEvent.click(finishBtn);
    fireEvent.click(finishBtn);

    expect(onFinish).toHaveBeenCalledTimes(1);
    expect(onFinish).toHaveBeenCalledWith(100);
  });

  it('pauses and resumes using remaining time without losing progress', () => {
    const onFinish = vi.fn();
    const { rerender } = render(
      <KaraokeStage phrases={['Line one', 'Line two']} onFinish={onFinish} paused={false} />
    );

    act(() => {
      vi.advanceTimersByTime(2500);
    });
    rerender(<KaraokeStage phrases={['Line one', 'Line two']} onFinish={onFinish} paused={true} />);

    act(() => {
      vi.advanceTimersByTime(15000);
    });
    expect(screen.getByText('0/2')).toBeInTheDocument();

    rerender(<KaraokeStage phrases={['Line one', 'Line two']} onFinish={onFinish} paused={false} />);
    act(() => {
      vi.advanceTimersByTime(3499);
    });
    expect(screen.getByText('0/2')).toBeInTheDocument();

    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(screen.getByText('1/2')).toBeInTheDocument();
  });

  it('cleans up the timer on unmount and handles empty phrases safely', () => {
    const clearSpy = vi.spyOn(window, 'clearTimeout');
    const { unmount } = render(<KaraokeStage phrases={['Line one']} onFinish={vi.fn()} />);
    unmount();
    expect(clearSpy).toHaveBeenCalled();
    clearSpy.mockRestore();

    const emptyFinish = vi.fn();
    render(<KaraokeStage phrases={[]} onFinish={emptyFinish} />);
    expect(screen.getByText('100% cleared')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /boss cleared/i }));
    expect(emptyFinish).toHaveBeenCalledTimes(1);
    expect(emptyFinish).toHaveBeenCalledWith(0);
  });
});
