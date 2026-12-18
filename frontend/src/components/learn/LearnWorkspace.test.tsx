import type { ReactNode } from "react";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it, vi } from "vitest";
import { LearnWorkspace } from "./LearnWorkspace";

vi.mock("@/components/AppLayout", () => ({
  AppLayout: ({ children }: { children: ReactNode }) => <>{children}</>,
}));

function renderWorkspace(path: string, activeLessonId: string | null, progress: Record<string, { done?: boolean }> = {}) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route
          path="*"
          element={
            <LearnWorkspace activeLessonId={activeLessonId} progress={progress}>
              <p>Lesson content</p>
            </LearnWorkspace>
          }
        />
      </Routes>
    </MemoryRouter>,
  );
}

describe("Learn course directory", () => {
  it("shows all 18 canonical lessons in the three expandable groups", () => {
    renderWorkspace("/learn", null);

    const directory = screen.getByRole("navigation", { name: "Learn course directory" });
    const lessonLinks = within(directory).getAllByRole("link").filter((link) =>
      link.getAttribute("href")?.startsWith("/learn/"),
    );

    expect(lessonLinks).toHaveLength(18);
    expect(screen.getByRole("button", { name: "Collapse Easy lessons" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "Collapse Medium lessons" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "Collapse Hard lessons" })).toBeTruthy();
  });

  it("highlights the current lesson and marks completed lessons", () => {
    renderWorkspace("/learn/voice-3p", "voice-3p", { "calm-and-grounded": { done: true } });

    expect(screen.getByRole("link", { name: "Voice 3P: Pitch, Pace, Pause", current: "page" })).toBeTruthy();
    expect(screen.getByRole("link", { name: /Calm & Grounded.*Completed/ })).toBeTruthy();
  });

  it("collapses a difficulty group and opens the directory as a mobile dialog", () => {
    renderWorkspace("/learn", null);

    fireEvent.click(screen.getByRole("button", { name: "Collapse Easy lessons" }));
    expect(screen.queryByRole("link", { name: "Calm & Grounded" })).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "Open lesson directory" }));
    const dialog = screen.getByRole("dialog", { name: "Learn Mode" });
    expect(within(dialog).getByRole("link", { name: "Welcome" })).toBeTruthy();
  });
});
