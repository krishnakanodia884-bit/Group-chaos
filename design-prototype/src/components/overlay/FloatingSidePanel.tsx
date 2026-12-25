import { useEffect, useRef, useState } from "react";
import {
  ArrowDown,
  ArrowRight,
  ArrowUp,
  EyeSlash,
  SidebarSimple,
  Swap,
  X,
} from "@phosphor-icons/react";
import { PhaseBadge } from "@/components/layout/PhaseBadge";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Switch } from "@/components/ui/switch";
import type { CapturedMessage, ShiftUpdate } from "@/data/mockData";
import { cn, formatShortTime } from "@/lib/utils";

export interface SidePanelState {
  enabled: boolean;
  dockSide: "left" | "right";
  verticalPct: number; // 18 to 72
}

interface FloatingSidePanelModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  panelState: SidePanelState;
  onUpdatePanelState: (next: SidePanelState) => void;
  shifts: ShiftUpdate[];
  messages: CapturedMessage[];
}

export function FloatingSidePanelModal({
  open,
  onOpenChange,
  panelState,
  onUpdatePanelState,
  shifts,
  messages,
}: FloatingSidePanelModalProps) {
  const [drawerOpen, setDrawerOpen] = useState(true);
  const [viewMode, setViewMode] = useState<"cards" | "messages">("cards");
  const [chatDraft, setChatDraft] = useState("");
  const [chatLog, setChatLog] = useState<Array<{ id: string; sender: string; text: string; mine?: boolean }>>([
    {
      id: "w1",
      sender: "Aarav (CR)",
      text: "Kal subah 10 baje wali DBMS lab 11:15 pe shift ho gayi hai. LT-2 ki jagah CS-304.",
    },
    {
      id: "w2",
      sender: "Kabir M.",
      text: "Ok noted! Anyone bringing extra printouts?",
    },
  ]);

  const frameRef = useRef<HTMLDivElement>(null);
  const dragStateRef = useRef<{ active: boolean; moved: boolean; startY: number }>({
    active: false,
    moved: false,
    startY: 0,
  });

  // Reset drawer state only when the modal opens (not on every drawerOpen toggle)
  useEffect(() => {
    if (open) {
      setDrawerOpen(panelState.enabled);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        if (drawerOpen) setDrawerOpen(false);
        else onOpenChange(false);
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, drawerOpen, onOpenChange]);

  if (!open) return null;

  function moveVertically(delta: number) {
    const next = Math.max(18, Math.min(72, panelState.verticalPct + delta));
    onUpdatePanelState({ ...panelState, verticalPct: next });
  }

  function toggleDockSide() {
    onUpdatePanelState({
      ...panelState,
      dockSide: panelState.dockSide === "right" ? "left" : "right",
    });
  }

  function handlePointerDown(e: React.PointerEvent<HTMLButtonElement>) {
    dragStateRef.current = { active: true, moved: false, startY: e.clientY };
    e.currentTarget.setPointerCapture(e.pointerId);
  }

  function handlePointerMove(e: React.PointerEvent<HTMLButtonElement>) {
    if (!dragStateRef.current.active || !frameRef.current) return;
    if (Math.abs(e.clientY - dragStateRef.current.startY) > 6) {
      dragStateRef.current.moved = true;
    }
    const rect = frameRef.current.getBoundingClientRect();
    const relY = ((e.clientY - rect.top) / rect.height) * 100;
    const relX = e.clientX - rect.left;
    onUpdatePanelState({
      ...panelState,
      verticalPct: Math.max(18, Math.min(72, Math.round(relY))),
      dockSide: relX < rect.width / 2 ? "left" : "right",
    });
  }

  function handlePointerUp() {
    const wasMoved = dragStateRef.current.moved;
    dragStateRef.current.active = false;
    if (!wasMoved) {
      setDrawerOpen((prev) => !prev);
    }
  }

  function handleTabKeyDown(e: React.KeyboardEvent<HTMLButtonElement>) {
    if (e.key === "ArrowUp") {
      e.preventDefault();
      moveVertically(-8);
    } else if (e.key === "ArrowDown") {
      e.preventDefault();
      moveVertically(8);
    } else if (e.key === "ArrowLeft") {
      e.preventDefault();
      onUpdatePanelState({ ...panelState, dockSide: "left" });
    } else if (e.key === "ArrowRight") {
      e.preventDefault();
      onUpdatePanelState({ ...panelState, dockSide: "right" });
    }
  }

  function sendSimulatedMessage(e: React.FormEvent) {
    e.preventDefault();
    const trimmed = chatDraft.trim();
    if (!trimmed) return;
    setChatLog((prev) => [
      ...prev,
      { id: `w-${Date.now()}`, sender: "You", text: trimmed, mine: true },
    ]);
    setChatDraft("");
  }

  const activeShifts = shifts.filter((s) => !s.dismissed);
  const groupedMessages = messages.reduce<Record<string, CapturedMessage[]>>((acc, m) => {
    const key = m.subject || "Untagged";
    if (!acc[key]) acc[key] = [];
    acc[key].push(m);
    return acc;
  }, {});

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-labelledby="side-panel-modal-title"
      style={{ backgroundColor: "var(--gc-scrim)" }}
      onClick={(e) => {
        if (e.target === e.currentTarget) onOpenChange(false);
      }}
    >
      <div
        className="flex max-h-[92dvh] w-full max-w-[440px] flex-col overflow-hidden rounded-xl border border-border-strong bg-card text-foreground"
        style={{ boxShadow: "var(--gc-shadow-floating)" }}
      >
        {/* Prototype bar */}
        <div className="flex items-center justify-between gap-2 border-b border-border bg-card px-4 py-2.5">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <h2
                id="side-panel-modal-title"
                className="font-display text-[16px] font-bold leading-5 text-foreground"
              >
                Side panel preview
              </h2>
              <PhaseBadge phase={2} />
            </div>
            <p className="text-[12px] text-muted-foreground">
              Drag the edge tab or use the dock buttons below.
            </p>
          </div>
          <Button
            variant="ghost"
            size="icon"
            onClick={() => onOpenChange(false)}
            aria-label="Close side panel preview"
          >
            <X size={20} weight="regular" aria-hidden="true" />
          </Button>
        </div>

        {/* Simulated WhatsApp phone viewport */}
        <div
          ref={frameRef}
          className="relative flex min-h-[430px] flex-1 flex-col overflow-hidden"
          style={{
            backgroundColor: "var(--gc-wa-bg)",
            color: "var(--gc-wa-ink)",
          }}
        >
          {/* Fake WhatsApp header */}
          <div
            className="flex items-center justify-between px-4 py-3 text-white"
            style={{ backgroundColor: "var(--gc-wa-header)" }}
          >
            <div>
              <p className="text-[15px] font-semibold leading-5">
                DBMS Lab Section 2
              </p>
              <p className="text-[12px] text-white/80">
                Simulated WhatsApp screen (not real chats)
              </p>
            </div>
          </div>

          {/* Fake WhatsApp chat feed (proves typing works while tab is visible) */}
          <div className="flex-1 space-y-2.5 overflow-y-auto p-3.5 pb-16">
            {chatLog.map((msg) => (
              <div
                key={msg.id}
                className={cn(
                  "max-w-[82%] rounded-md px-3 py-2 text-[14px] leading-5",
                  msg.mine ? "ml-auto" : "mr-auto",
                )}
                style={{
                  backgroundColor: msg.mine
                    ? "var(--gc-wa-bubble-out)"
                    : "var(--gc-wa-bubble-in)",
                  color: "var(--gc-wa-ink)",
                }}
              >
                {!msg.mine && (
                  <p
                    className="mb-0.5 text-[12px] font-semibold"
                    style={{ color: "var(--gc-wa-muted)" }}
                  >
                    {msg.sender}
                  </p>
                )}
                <p>{msg.text}</p>
              </div>
            ))}
          </div>

          {/* Working input inside simulated WhatsApp to prove tab does not block typing */}
          <form
            onSubmit={sendSimulatedMessage}
            className="flex items-center gap-2 border-t border-black/10 bg-white/90 px-3 py-2 dark:bg-black/35"
          >
            <input
              type="text"
              value={chatDraft}
              onChange={(e) => setChatDraft(e.target.value)}
              placeholder="Test typing in WhatsApp..."
              aria-label="Test typing in simulated WhatsApp chat"
              className="min-h-12 flex-1 rounded-full border border-border-strong bg-card px-4 text-[14px] text-foreground placeholder:text-muted-foreground"
            />
            <Button type="submit" size="sm" className="rounded-full px-4">
              Send
            </Button>
          </form>

          {/* Draggable floating edge tab */}
          {!panelState.enabled && (
            <div className="absolute right-3 top-[74px] z-20 flex items-center gap-2 rounded-md border border-border-strong bg-card px-3 py-2 text-[12px] font-medium text-foreground" style={{ boxShadow: "var(--gc-shadow-floating)" }}>
              <span>Overlay tab is off by default.</span>
              <Button
                size="sm"
                onClick={() => {
                  onUpdatePanelState({ ...panelState, enabled: true });
                  setDrawerOpen(true);
                }}
              >
                Turn on
              </Button>
            </div>
          )}

          {panelState.enabled && !drawerOpen && (
            <button
              type="button"
              onPointerDown={handlePointerDown}
              onPointerMove={handlePointerMove}
              onPointerUp={handlePointerUp}
              onKeyDown={handleTabKeyDown}
              aria-label="Open Group Chaos side panel. Use arrow keys or dock buttons to move."
              style={{
                top: `${panelState.verticalPct}%`,
                transform: "translateY(-50%)",
                boxShadow: "var(--gc-shadow-floating)",
              }}
              className={cn(
                "absolute z-20 flex h-14 min-w-12 touch-none items-center justify-center gap-1 border border-border-strong bg-primary px-2.5 text-[12px] font-semibold text-primary-foreground",
                panelState.dockSide === "right"
                  ? "right-0 rounded-l-full border-r-0"
                  : "left-0 rounded-r-full border-l-0",
              )}
            >
              <SidebarSimple size={18} weight="regular" aria-hidden="true" />
              <span>GC</span>
            </button>
          )}

          {/* Outside-tap backdrop & open floating side panel */}
          {panelState.enabled && drawerOpen && (
            <div
              className="absolute inset-0 z-30 flex"
              style={{ backgroundColor: "rgba(11, 17, 26, 0.36)" }}
              onClick={(e) => {
                if (e.target === e.currentTarget) setDrawerOpen(false);
              }}
            >
              <aside
                aria-label="Floating updates panel"
                style={{ boxShadow: "var(--gc-shadow-floating)" }}
                className={cn(
                  "flex h-full w-[min(86%,312px)] flex-col border-border-strong bg-card text-foreground",
                  panelState.dockSide === "right"
                    ? "ml-auto border-l gc-sheet-right"
                    : "mr-auto border-r gc-sheet-left",
                )}
              >
                <div className="flex items-center justify-between gap-2 border-b border-border px-3 py-2">
                  <span className="font-display text-[15px] font-bold">
                    Watched updates
                  </span>
                  <div className="flex items-center gap-1">
                    <Button
                      variant="ghost"
                      size="icon"
                      onClick={() => setDrawerOpen(false)}
                      aria-label="Hide side panel to edge tab"
                    >
                      <EyeSlash size={18} weight="regular" aria-hidden="true" />
                    </Button>
                  </div>
                </div>

                {/* Toggle: Phase 3 cards vs Phase 1/2 grouped messages */}
                <div className="flex gap-1 border-b border-border bg-subtle p-1.5">
                  <button
                    type="button"
                    onClick={() => setViewMode("cards")}
                    aria-pressed={viewMode === "cards"}
                    className={cn(
                      "min-h-12 flex-1 rounded-sm px-2 text-[13px] font-medium transition-colors",
                      viewMode === "cards"
                        ? "border border-border bg-card text-foreground"
                        : "text-muted-foreground hover:text-foreground",
                    )}
                  >
                    Cards (P3)
                  </button>
                  <button
                    type="button"
                    onClick={() => setViewMode("messages")}
                    aria-pressed={viewMode === "messages"}
                    className={cn(
                      "min-h-12 flex-1 rounded-sm px-2 text-[13px] font-medium transition-colors",
                      viewMode === "messages"
                        ? "border border-border bg-card text-foreground"
                        : "text-muted-foreground hover:text-foreground",
                    )}
                  >
                    By subject
                  </button>
                </div>

                <div className="flex-1 space-y-2.5 overflow-y-auto p-3">
                  {viewMode === "cards" ? (
                    activeShifts.length === 0 ? (
                      <p className="text-[13px] text-muted-foreground">
                        No active updates right now.
                      </p>
                    ) : (
                      activeShifts.map((s) => (
                        <div
                          key={s.id}
                          className="rounded-md border border-border bg-subtle p-2.5"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <Badge variant="neutral">{s.subject}</Badge>
                            <span className="text-[12px] font-medium text-muted-foreground">
                              {s.resolved ? "Acked" : s.statusLabel}
                            </span>
                          </div>
                          <p className="mt-1 text-[14px] font-semibold text-foreground">
                            {s.title}
                          </p>
                          {s.diffs[0] && (
                            <p className="mt-1 flex flex-wrap items-center gap-1.5 text-[12px] tabular-nums">
                              <span className="text-muted-foreground line-through">
                                {s.diffs[0].oldValue}
                              </span>
                              <ArrowRight
                                size={12}
                                weight="regular"
                                aria-label="changed to"
                                className="text-muted-foreground"
                              />
                              <span className="font-semibold text-foreground">
                                {s.confirmedOption && s.diffs[0].label === "Venue"
                                  ? s.confirmedOption
                                  : s.diffs[0].newValue}
                              </span>
                            </p>
                          )}
                        </div>
                      ))
                    )
                  ) : (
                    Object.entries(groupedMessages).map(([subject, msgs]) => (
                      <div
                        key={subject}
                        className="rounded-md border border-border bg-subtle p-2.5"
                      >
                        <p className="text-[12px] font-semibold text-primary-text">
                          {subject}
                        </p>
                        <ul className="mt-1.5 space-y-1.5">
                          {msgs.slice(0, 2).map((m) => (
                            <li key={m.id} className="text-[13px] leading-4 text-foreground">
                              <span className="font-semibold">{m.sender}: </span>
                              {m.text}{" "}
                              <span className="tabular-nums text-[12px] text-muted-foreground">
                                {formatShortTime(m.messageTime)}
                              </span>
                            </li>
                          ))}
                        </ul>
                      </div>
                    ))
                  )}
                </div>

                {/* Explicit lock-screen privacy note */}
                <p className="border-t border-border bg-subtle/60 px-3 py-2 text-[12px] text-muted-foreground">
                  Message text hidden on lock screen. Tap outside to close.
                </p>
              </aside>
            </div>
          )}
        </div>

        {/* Bottom accessible controls: non-drag move/dock alternative + off switch */}
        <div className="space-y-2 border-t border-border bg-card p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-[13px] font-medium text-foreground">
              Overlay service {panelState.enabled ? "running" : "stopped"}
            </span>
            <Switch
              checked={panelState.enabled}
              onCheckedChange={(enabled) => {
                onUpdatePanelState({ ...panelState, enabled });
                if (enabled) setDrawerOpen(false);
              }}
              aria-label="Toggle floating side panel service"
            />
          </div>

          <div className="flex flex-wrap gap-2">
            <Button
              variant="outline"
              size="sm"
              disabled={!panelState.enabled}
              onClick={() => moveVertically(-12)}
            >
              <ArrowUp size={15} weight="regular" aria-hidden="true" />
              Up
            </Button>
            <Button
              variant="outline"
              size="sm"
              disabled={!panelState.enabled}
              onClick={() => moveVertically(12)}
            >
              <ArrowDown size={15} weight="regular" aria-hidden="true" />
              Down
            </Button>
            <Button
              variant="outline"
              size="sm"
              disabled={!panelState.enabled}
              onClick={toggleDockSide}
            >
              <Swap size={15} weight="regular" aria-hidden="true" />
              Dock {panelState.dockSide === "right" ? "left" : "right"}
            </Button>
            <Button
              variant="secondary"
              size="sm"
              disabled={!panelState.enabled}
              onClick={() => setDrawerOpen((prev) => !prev)}
            >
              {drawerOpen ? "Collapse" : "Open tab"}
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}

interface MiniOverlayPreviewProps {
  panelState: SidePanelState;
  shiftsCount: number;
  onOpenFullPreview: () => void;
}

export function MiniOverlayPreview({
  panelState,
  shiftsCount,
  onOpenFullPreview,
}: MiniOverlayPreviewProps) {
  return (
    <section className="rounded-lg border border-border bg-card p-4">
      <div className="flex items-center justify-between gap-2">
        <h2 className="font-display text-[15px] font-semibold text-foreground">
          WhatsApp edge preview
        </h2>
        <PhaseBadge phase={2} />
      </div>
      <p className="mt-1 text-[13px] leading-5 text-muted-foreground">
        Optional floating pill over WhatsApp. Off by default on your phone.
      </p>

      <div
        className="relative mt-3 h-[196px] overflow-hidden rounded-md border border-border"
        style={{ backgroundColor: "var(--gc-wa-bg)" }}
      >
        <div
          className="px-3 py-2 text-[12px] font-semibold text-white"
          style={{ backgroundColor: "var(--gc-wa-header)" }}
        >
          DBMS Lab Section 2
        </div>
        <div className="space-y-2 p-2.5">
          <div
            className="w-[78%] rounded-sm px-2.5 py-1.5 text-[12px]"
            style={{
              backgroundColor: "var(--gc-wa-bubble-in)",
              color: "var(--gc-wa-ink)",
            }}
          >
            Kal 10 baje wali lab 11:15 pe shift ho gayi hai.
          </div>
          <div
            className="ml-auto w-[62%] rounded-sm px-2.5 py-1.5 text-[12px]"
            style={{
              backgroundColor: "var(--gc-wa-bubble-out)",
              color: "var(--gc-wa-ink)",
            }}
          >
            Noted, room CS-304!
          </div>
        </div>

        {panelState.enabled && (
          <div
            style={{ top: `${panelState.verticalPct}%`, transform: "translateY(-50%)" }}
            className={cn(
              "absolute flex h-10 items-center gap-1 bg-primary px-2 text-[12px] font-semibold text-primary-foreground",
              panelState.dockSide === "right"
                ? "right-0 rounded-l-full"
                : "left-0 rounded-r-full",
            )}
          >
            <SidebarSimple size={14} weight="regular" aria-hidden="true" />
            <span className="tabular-nums">{shiftsCount}</span>
          </div>
        )}

        {!panelState.enabled && (
          <>
            <div
              aria-hidden="true"
              style={{ top: "48%", transform: "translateY(-50%)" }}
              className="absolute right-0 flex h-10 w-10 items-center justify-center rounded-l-full border border-r-0 border-dashed border-black/35 bg-white/45 text-black/65 dark:border-white/35 dark:bg-black/35 dark:text-white/75"
            >
              <SidebarSimple size={14} weight="regular" />
            </div>
            <div className="absolute inset-x-3 bottom-3 rounded-sm bg-card/95 px-2.5 py-1.5 text-[12px] font-medium text-muted-foreground">
              Overlay tab is off by default
            </div>
          </>
        )}
      </div>

      <Button
        variant="secondary"
        className="mt-3 w-full"
        onClick={onOpenFullPreview}
      >
        <SidebarSimple size={18} weight="regular" aria-hidden="true" />
        Open interactive preview
      </Button>
    </section>
  );
}
