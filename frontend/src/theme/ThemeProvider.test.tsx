import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { ThemeToggle } from "../components/layout/ThemeToggle";
import { ThemeProvider } from "./ThemeProvider";

describe("theme", () => {
  it("cycles light → dark → system and remembers the choice", async () => {
    localStorage.setItem("ph-theme", "light");
    render(
      <ThemeProvider>
        <ThemeToggle />
      </ThemeProvider>,
    );
    const user = userEvent.setup();
    expect(document.documentElement).not.toHaveClass("dark");

    await user.click(screen.getByRole("button", { name: /switch to dark/i }));
    expect(document.documentElement).toHaveClass("dark");
    expect(localStorage.getItem("ph-theme")).toBe("dark");

    await user.click(screen.getByRole("button", { name: /switch to system/i }));
    // jsdom's matchMedia (test setup) reports "light", so system resolves to light.
    expect(document.documentElement).not.toHaveClass("dark");
    expect(localStorage.getItem("ph-theme")).toBe("system");
  });
});
