import type { ReactNode } from "react";
import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import Learn from "./Learn";

vi.mock("@/components/AppLayout", () => ({
  AppLayout: ({ children }: { children: ReactNode }) => <>{children}</>,
}));

function renderLearnPage() {
  return render(
    <MemoryRouter initialEntries={["/learn"]}>
      <Routes>
        <Route path="/learn" element={<Learn />} />
      </Routes>
    </MemoryRouter>,
  );
}

describe("Learn welcome page", () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it("introduces the course and starts at lesson one", () => {
    renderLearnPage();

    expect(screen.getByRole("heading", { name: "Make your ideas easier to share." })).toBeTruthy();
    expect(screen.getByRole("link", { name: /Start Learning/ }).getAttribute("href")).toBe("/learn/calm-and-grounded");
    expect(screen.getByText("5 lessons")).toBeTruthy();
    expect(screen.getByText("7 lessons")).toBeTruthy();
    expect(screen.getByText("6 lessons")).toBeTruthy();
    expect(screen.queryByRole("link", { name: /Continue:/ })).toBeNull();
  });

  it("offers a continue action for the saved canonical lesson", () => {
    localStorage.setItem("learn:last-active", "voice-3p");
    renderLearnPage();

    expect(screen.getByRole("link", { name: /Continue: Voice 3P/ }).getAttribute("href")).toBe("/learn/voice-3p");
  });

  it("offers a sensible continue action for existing completion progress", () => {
    localStorage.setItem("learn:calm-and-grounded", JSON.stringify({ done: true }));
    renderLearnPage();

    expect(screen.getByRole("link", { name: /Continue: Build Your Confidence/ }).getAttribute("href"))
      .toBe("/learn/build-your-confidence");
  });
});
