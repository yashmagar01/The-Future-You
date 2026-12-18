import type { ReactNode } from "react";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { learnLessons } from "@/data/flashLessons";
import LearnLessonPage, { LegacyFlashLessonRedirect } from "./LearnLessonPage";

vi.mock("@/components/AppLayout", () => ({
  AppLayout: ({ children }: { children: ReactNode }) => <>{children}</>,
}));

const renderLearnRoute = (path: string) => render(
  <MemoryRouter initialEntries={[path]}>
    <Routes>
      <Route path="/learn/flash/:lessonId" element={<LegacyFlashLessonRedirect />} />
      <Route path="/learn/:lessonId" element={<LearnLessonPage />} />
    </Routes>
  </MemoryRouter>,
);

afterEach(() => {
  cleanup();
  localStorage.clear();
});

describe("Learn lesson routes", () => {
  it("opens each canonical lesson ID exactly as its catalog entry", () => {
    for (const lesson of learnLessons) {
      const { container, unmount } = renderLearnRoute(`/learn/${lesson.id}`);
      expect(screen.getByRole("heading", { level: 1, name: lesson.title })).toBeTruthy();
      const introduction = lesson.content.find((block) => block.type === "paragraph");
      expect(introduction).toBeDefined();
      if (!introduction || introduction.type !== "paragraph") throw new Error(`Missing introduction for ${lesson.id}`);
      expect(screen.getByText(introduction.paragraphs[0])).toBeTruthy();
      expect(screen.getByRole("heading", { level: 2, name: lesson.visual.title })).toBeTruthy();
      expect(screen.getByText(lesson.recap)).toBeTruthy();
      expect(screen.getByRole("heading", { name: "Watch and learn more" })).toBeTruthy();
      expect(screen.getByRole("img", { name: `${lesson.video.title} - Video thumbnail` })).toBeTruthy();
      expect(screen.getByRole("button", { name: `Play video: ${lesson.video.title}` })).toBeTruthy();
      expect(container.querySelector(".aspect-video")).toBeTruthy();
      expect(container.querySelector("iframe")).toBeNull();
      expect(screen.getByRole("link", { name: /Open Play challenge/ }).getAttribute("href"))
        .toBe(`/play?level=${lesson.playLevelId}`);
      unmount();
    }
  }, 15_000);

  it("plays the replacement Staying Calm in Conflict video in the embedded player", () => {
    const lesson = learnLessons.find((item) => item.id === "staying-calm-in-conflict");
    if (!lesson) throw new Error("Missing Staying Calm in Conflict lesson");

    const { container } = renderLearnRoute(`/learn/${lesson.id}`);
    fireEvent.click(screen.getByRole("button", { name: `Play video: ${lesson.video.title}` }));
    expect(container.querySelector("iframe")?.getAttribute("src"))
      .toBe("https://www.youtube-nocookie.com/embed/OntE3tCaUR0?autoplay=1&rel=0");
  });

  it("redirects legacy lesson URLs to canonical lessons without showing obsolete pages", () => {
    const { unmount } = renderLearnRoute("/learn/flash/seven-cs");
    expect(screen.getByRole("heading", { level: 1, name: "The 7 Cs of Communication" })).toBeTruthy();
    unmount();

    const fillerRoute = renderLearnRoute("/learn/cutting-filler-words");
    expect(screen.getByRole("heading", { level: 1, name: "Clean Speech" })).toBeTruthy();
    fillerRoute.unmount();

    renderLearnRoute("/learn/tone-and-expression");
    expect(screen.getByRole("heading", { level: 1, name: "Voice 3P: Pitch, Pace, Pause" })).toBeTruthy();
  });

  it("shows listening as a responsive connected sequence", () => {
    const lesson = learnLessons.find((item) => item.id === "listen-like-a-pro");
    if (!lesson) throw new Error("Missing listening lesson");

    renderLearnRoute(`/learn/${lesson.id}`);
    expect(lesson.visual.kind).toBe("sequence");
    expect(lesson.visual.description).toContain("listen again");
    const diagram = screen.getByRole("figure", { name: lesson.visual.title });
    expect(diagram.querySelectorAll('svg[aria-hidden="true"].text-green-700').length).toBeGreaterThan(0);
  });

  it("does not resolve unknown or obsolete IDs as lessons", () => {
    renderLearnRoute("/learn/obsolete-lesson");
    expect(screen.getByRole("heading", { name: "Lesson not found" })).toBeTruthy();
  });
});
