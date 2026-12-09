import { describe, expect, it } from "vitest";
import { formatLpa, initials, lpaToPaise, paiseToLpa, parseNumberInput, safeRedirectPath } from "./format";

describe("money", () => {
  it("converts LPA to integer paise without floating-point drift", () => {
    expect(lpaToPaise(12)).toBe(120_000_000);
    expect(lpaToPaise(4.5)).toBe(45_000_000);
    expect(lpaToPaise(0.1 + 0.2)).toBe(3_000_000); // 0.30000000000000004 LPA
  });

  it("round-trips and formats", () => {
    expect(paiseToLpa(120_000_000)).toBe(12);
    expect(formatLpa(125_000_000)).toBe("₹12.5 LPA");
  });
});

describe("parseNumberInput", () => {
  it("treats blank as null, not zero", () => {
    expect(parseNumberInput("")).toBeNull();
    expect(parseNumberInput("   ")).toBeNull();
    expect(parseNumberInput("0")).toBe(0);
    expect(parseNumberInput("7.42")).toBe(7.42);
  });
});

describe("safeRedirectPath (open-redirect protection)", () => {
  it.each([
    ["/app/profile", "/app/profile"],
    ["/app?tab=skills", "/app?tab=skills"],
    [null, "/app"],
    ["", "/app"],
    ["https://evil.example", "/app"],
    ["//evil.example/phish", "/app"],
    ["/\\evil.example", "/app"],
    ["javascript:alert(1)", "/app"],
  ])("%s → %s", (input, expected) => {
    expect(safeRedirectPath(input)).toBe(expected);
  });
});

describe("initials", () => {
  it("uses first and last name", () => {
    expect(initials("Asha Rani Sharma")).toBe("AS");
    expect(initials("ravi")).toBe("R");
    expect(initials("  ")).toBe("?");
  });
});
