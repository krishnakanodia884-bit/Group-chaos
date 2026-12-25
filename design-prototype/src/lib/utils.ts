import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

export function formatShortTime(iso: string): string {
  const date = new Date(iso);
  return date
    .toLocaleTimeString("en-IN", {
      hour: "2-digit",
      minute: "2-digit",
      hour12: true,
    })
    .toUpperCase();
}

export function formatCapturedAt(iso: string | null): string {
  if (!iso) return "Not captured yet";
  const date = new Date(iso);
  const now = new Date("2026-12-24T19:20:00+05:30");
  const diffMin = Math.round((now.getTime() - date.getTime()) / 60000);
  const timeStr = date.toLocaleTimeString("en-IN", {
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  });
  if (diffMin < 1) return `Just now (${timeStr})`;
  if (diffMin < 60) return `${diffMin}m ago (${timeStr})`;
  const day = date.toLocaleDateString("en-IN", { day: "numeric", month: "short" });
  return `${day}, ${timeStr}`;
}
