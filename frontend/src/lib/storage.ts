/**
 * localStorage that never throws (private mode, blocked storage). Only for small UI
 * conveniences like the theme or the collapsed sidebar — never for user data or tokens.
 */
export const storage = {
  get(key: string): string | null {
    try {
      return window.localStorage.getItem(key);
    } catch {
      return null;
    }
  },
  set(key: string, value: string): void {
    try {
      window.localStorage.setItem(key, value);
    } catch {
      // ignore: the preference just won't persist
    }
  },
};
