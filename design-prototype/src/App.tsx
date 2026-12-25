import { useEffect, useMemo, useRef, useState } from "react";
import { MagnifyingGlass, X } from "@phosphor-icons/react";
import { DeadlineRow } from "@/components/cards/DeadlineRow";
import { GroupMessagesAccordion } from "@/components/cards/GroupMessagesAccordion";
import { GroupPickerCard } from "@/components/cards/GroupPickerCard";
import { LinkNoticeRow } from "@/components/cards/LinkNoticeRow";
import { PermissionStatusCard } from "@/components/cards/PermissionStatusCard";
import { RevisionTicket } from "@/components/cards/RevisionTicket";
import { StateSurface } from "@/components/feedback/StateSurface";
import { AppShell } from "@/components/layout/AppShell";
import {
  FloatingSidePanelModal,
  MiniOverlayPreview,
  type SidePanelState,
} from "@/components/overlay/FloatingSidePanel";
import { Input } from "@/components/ui/input";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import {
  INITIAL_DEADLINES,
  INITIAL_GROUPS,
  INITIAL_LINKS,
  INITIAL_MESSAGES,
  INITIAL_SHIFTS,
  NOISE_EXAMPLE,
  type AppTab,
  type DemoScenario,
  type UrgencyBucket,
} from "@/data/mockData";
import { cn } from "@/lib/utils";

const BUCKET_META: Array<{ key: UrgencyBucket; label: string }> = [
  { key: "overdue", label: "Overdue" },
  { key: "today", label: "Due today" },
  { key: "week", label: "This week" },
  { key: "later", label: "Later" },
];

export default function App() {
  const [activeTab, setActiveTab] = useState<AppTab>("today");
  const [todayView, setTodayView] = useState<"updates" | "raw">("updates");
  const [scenario, setScenario] = useState<DemoScenario>("normal");
  const [showPhase1Only, setShowPhase1Only] = useState(false);

  const [isDark, setIsDark] = useState<boolean>(() =>
    document.documentElement.classList.contains("dark"),
  );

  const [groups, setGroups] = useState(INITIAL_GROUPS);
  const [messages, setMessages] = useState(INITIAL_MESSAGES);
  const [shifts, setShifts] = useState(INITIAL_SHIFTS);
  const [deadlines, setDeadlines] = useState(INITIAL_DEADLINES);
  const [links, setLinks] = useState(INITIAL_LINKS);

  const [linkQuery, setLinkQuery] = useState("");
  const [linkSubjectFilter, setLinkSubjectFilter] = useState<string>("All");
  const [deadlineFilter, setDeadlineFilter] = useState<"active" | "all">("active");
  const [accessGranted, setAccessGranted] = useState(true);
  const [statusBanner, setStatusBanner] = useState<string | null>(null);
  const [toastMsg, setToastMsg] = useState<string | null>(null);
  const [sidePanelModalOpen, setSidePanelModalOpen] = useState(false);
  const [sidePanelState, setSidePanelState] = useState<SidePanelState>({
    enabled: false,
    dockSide: "right",
    verticalPct: 48,
  });

  const toastTimerRef = useRef<number | null>(null);

  useEffect(() => {
    document.documentElement.classList.toggle("dark", isDark);
    try {
      localStorage.setItem("gc-theme", isDark ? "dark" : "light");
    } catch {
      // ignore storage errors
    }
  }, [isDark]);

  // If user switches to Phase 1 scope while on a future tab, navigate to Today/Messages
  useEffect(() => {
    if (showPhase1Only && (activeTab === "deadlines" || activeTab === "links")) {
      setActiveTab("today");
    }
    if (showPhase1Only) {
      setTodayView("raw");
    }
  }, [showPhase1Only, activeTab]);

  // Sync permission-denied scenario with accessGranted toggle
  const effectiveGranted = scenario === "permission-denied" ? false : accessGranted;

  function showToast(msg: string) {
    setToastMsg(msg);
    if (toastTimerRef.current) window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setToastMsg(null), 3200);
  }

  function handleResetDemo() {
    setGroups(INITIAL_GROUPS);
    setMessages(INITIAL_MESSAGES);
    setShifts(INITIAL_SHIFTS);
    setDeadlines(INITIAL_DEADLINES);
    setLinks(INITIAL_LINKS);
    setLinkQuery("");
    setLinkSubjectFilter("All");
    setDeadlineFilter("active");
    setAccessGranted(true);
    setScenario("normal");
    setStatusBanner(null);
    setShowPhase1Only(false);
    setTodayView("updates");
    setSidePanelState({ enabled: false, dockSide: "right", verticalPct: 48 });
    showToast("Sample data reset");
  }

  function handleDeleteAllData() {
    setGroups([]);
    setMessages([]);
    setShifts([]);
    setDeadlines([]);
    setLinks([]);
    setStatusBanner("Deleted all saved messages and groups.");
    showToast("Deleted all local sample data");
  }

  function handleToggleWatched(groupId: string, watched: boolean) {
    setGroups((prev) =>
      prev.map((g) => (g.id === groupId ? { ...g, isWatched: watched } : g)),
    );
    const target = groups.find((g) => g.id === groupId);
    if (target) {
      showToast(
        watched
          ? `Watching ${target.groupName}`
          : `Paused ${target.groupName}. New messages ignored.`,
      );
    }
  }

  function handleUpdateSubject(groupId: string, subject: string) {
    setGroups((prev) =>
      prev.map((g) => (g.id === groupId ? { ...g, subject } : g)),
    );
    setMessages((prev) =>
      prev.map((m) => (m.groupId === groupId ? { ...m, subject } : m)),
    );
    showToast(subject ? `Saved subject tag: ${subject}` : "Cleared subject tag");
  }

  function handleViewGroupMessages() {
    setActiveTab("today");
    setTodayView("raw");
  }

  function handleConfirmOption(id: string, option: string) {
    setShifts((prev) =>
      prev.map((s) =>
        s.id === id ? { ...s, resolved: true, confirmedOption: option } : s,
      ),
    );
    showToast(`Confirmed ${option}`);
  }

  function handleToggleResolved(id: string) {
    setShifts((prev) =>
      prev.map((s) => (s.id === id ? { ...s, resolved: !s.resolved } : s)),
    );
  }

  function handleDismissReview(id: string) {
    setShifts((prev) =>
      prev.map((s) => (s.id === id ? { ...s, dismissed: true } : s)),
    );
    showToast("Marked as not a shift");
  }

  function handleRestoreShift(id: string) {
    setShifts((prev) =>
      prev.map((s) =>
        s.id === id
          ? { ...s, resolved: false, dismissed: false, confirmedOption: undefined }
          : s,
      ),
    );
  }

  function handleToggleDeadline(id: string) {
    setDeadlines((prev) =>
      prev.map((d) => (d.id === id ? { ...d, completed: !d.completed } : d)),
    );
  }

  const watchedGroups = useMemo(
    () => groups.filter((g) => g.isWatched),
    [groups],
  );

  const urgentShiftCount = useMemo(
    () => shifts.filter((s) => !s.resolved && !s.dismissed).length,
    [shifts],
  );

  const reviewCount = useMemo(
    () =>
      shifts.filter((s) => s.kind === "review" && !s.resolved && !s.dismissed)
        .length,
    [shifts],
  );

  const filteredLinks = useMemo(() => {
    const q = linkQuery.trim().toLowerCase();
    return links.filter((item) => {
      const matchesSubject =
        linkSubjectFilter === "All" || item.subject === linkSubjectFilter;
      const matchesQuery =
        !q ||
        item.title.toLowerCase().includes(q) ||
        item.contextLine.toLowerCase().includes(q) ||
        item.domain.toLowerCase().includes(q) ||
        item.groupName.toLowerCase().includes(q) ||
        item.subject.toLowerCase().includes(q);
      return matchesSubject && matchesQuery;
    });
  }, [links, linkQuery, linkSubjectFilter]);

  const linkSubjects = useMemo(
    () => ["All", ...Array.from(new Set(links.map((l) => l.subject)))],
    [links],
  );

  const visibleDeadlines = useMemo(
    () =>
      deadlineFilter === "active"
        ? deadlines.filter((d) => !d.completed)
        : deadlines,
    [deadlines, deadlineFilter],
  );

  const pageTitleMap: Record<AppTab, { title: string; badge?: 2 | 3 }> = {
    today: showPhase1Only
      ? { title: "Messages" }
      : { title: "Today", badge: todayView === "updates" ? 3 : undefined },
    deadlines: { title: "Deadlines", badge: 3 },
    links: { title: "Links", badge: 2 },
    groups: { title: "Groups" },
    setup: { title: "Setup" },
  };

  const currentHeader = pageTitleMap[activeTab];

  function renderSimulatedBlocker() {
    if (scenario === "loading") {
      return <StateSurface variant="loading" />;
    }
    if (scenario === "error") {
      return (
        <StateSurface
          variant="error"
          actionLabel="Retry"
          onAction={() => setScenario("normal")}
        />
      );
    }
    if (scenario === "permission-denied" && activeTab !== "setup") {
      return (
        <StateSurface
          variant="permission-denied"
          actionLabel="Open Setup"
          onAction={() => setActiveTab("setup")}
          secondaryLabel="Restore demo access"
          onSecondaryAction={() => {
            setAccessGranted(true);
            setScenario("normal");
          }}
        />
      );
    }
    if (scenario === "empty" && activeTab !== "setup") {
      return (
        <StateSurface
          variant="empty"
          actionLabel={activeTab === "groups" ? "Reset sample data" : "Open Groups"}
          onAction={() =>
            activeTab === "groups" ? handleResetDemo() : setActiveTab("groups")
          }
        />
      );
    }
    return null;
  }

  const blocker = renderSimulatedBlocker();

  const todayRightRail =
    activeTab === "today" && !showPhase1Only ? (
      <MiniOverlayPreview
        panelState={sidePanelState}
        shiftsCount={urgentShiftCount}
        onOpenFullPreview={() => setSidePanelModalOpen(true)}
      />
    ) : undefined;

  return (
    <>
      <AppShell
        activeTab={activeTab}
        onSelectTab={(tab) => {
          setActiveTab(tab);
          window.scrollTo({ top: 0, behavior: "instant" as ScrollBehavior });
        }}
        title={currentHeader.title}
        titleBadge={currentHeader.badge}
        isDark={isDark}
        onToggleTheme={() => setIsDark((prev) => !prev)}
        scenario={scenario}
        onScenarioChange={setScenario}
        showPhase1Only={showPhase1Only}
        onTogglePhase1Only={setShowPhase1Only}
        onOpenSidePanel={() => setSidePanelModalOpen(true)}
        onResetDemo={handleResetDemo}
        rightRail={todayRightRail}
      >
        {/* TODAY / MESSAGES */}
        {activeTab === "today" &&
          (blocker ?? (
            <div className="space-y-4">
              {!showPhase1Only ? (
                <Tabs
                  value={todayView}
                  onValueChange={(v) => setTodayView(v as "updates" | "raw")}
                >
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <TabsList className="w-full sm:w-auto">
                      <TabsTrigger value="updates" className="tabular-nums">
                        Updates ({urgentShiftCount})
                      </TabsTrigger>
                      <TabsTrigger value="raw" className="tabular-nums">
                        Raw log ({messages.length})
                      </TabsTrigger>
                    </TabsList>

                    <p
                      role="status"
                      aria-atomic="true"
                      className="tabular-nums text-[13px] font-medium text-muted-foreground"
                    >
                      {todayView === "updates"
                        ? urgentShiftCount === 0
                          ? "All schedule shifts acknowledged"
                          : `${urgentShiftCount} active ${urgentShiftCount === 1 ? "update" : "updates"}${reviewCount > 0 ? `, ${reviewCount} needs review` : ""}`
                        : `${watchedGroups.length} watched ${watchedGroups.length === 1 ? "group" : "groups"}`}
                    </p>
                  </div>

                  <TabsContent value="updates" className="space-y-3">
                    {shifts.length === 0 ? (
                      <StateSurface
                        variant="empty"
                        title="No schedule changes detected"
                        description="Check Raw log for captured WhatsApp messages, or turn on more groups in Groups."
                        actionLabel="Open Raw log"
                        onAction={() => setTodayView("raw")}
                      />
                    ) : (
                      shifts.map((shift) => (
                        <RevisionTicket
                          key={shift.id}
                          shift={shift}
                          onConfirmOption={handleConfirmOption}
                          onToggleResolved={handleToggleResolved}
                          onDismissReview={handleDismissReview}
                          onRestore={handleRestoreShift}
                        />
                      ))
                    )}

                    {/* Quiet footnote clarifying English + Hinglish sample data & unwatched group */}
                    <div className="rounded-lg border border-border bg-subtle/70 p-3.5 text-[13px] leading-5 text-muted-foreground">
                      <p className="font-medium text-foreground">
                        Noise filtered locally
                      </p>
                      <p className="mt-0.5">
                        Example skipped chat from {NOISE_EXAMPLE.group}: &ldquo;{NOISE_EXAMPLE.sample}&rdquo; ({NOISE_EXAMPLE.reason})
                      </p>
                    </div>
                  </TabsContent>

                  <TabsContent value="raw" className="space-y-3">
                    <p className="text-[14px] text-muted-foreground">
                      Saved messages by group, newest first (auto-cleared after 72 hours).
                    </p>
                    {watchedGroups.length === 0 ? (
                      <StateSurface
                        variant="empty"
                        title="No captured messages yet"
                        description="Enable notification access in Setup, then turn on a WhatsApp group in Groups."
                        actionLabel="Open Groups"
                        onAction={() => setActiveTab("groups")}
                      />
                    ) : (
                      watchedGroups.map((group) => (
                        <GroupMessagesAccordion
                          key={group.id}
                          group={group}
                          messages={messages.filter((m) => m.groupId === group.id)}
                        />
                      ))
                    )}
                  </TabsContent>
                </Tabs>
              ) : (
                <div className="space-y-3">
                  <p className="text-[14px] text-muted-foreground">
                    Phase 1 view: saved messages by group, newest first (auto-cleared after 72 hours).
                  </p>
                  {watchedGroups.length === 0 ? (
                    <StateSurface
                      variant="empty"
                      title="No captured messages yet"
                      description="Enable notification access in Setup, then turn on a WhatsApp group in Groups."
                      actionLabel="Open Groups"
                      onAction={() => setActiveTab("groups")}
                    />
                  ) : (
                    watchedGroups.map((group) => (
                      <GroupMessagesAccordion
                        key={group.id}
                        group={group}
                        messages={messages.filter((m) => m.groupId === group.id)}
                      />
                    ))
                  )}
                </div>
              )}
            </div>
          ))}

        {/* DEADLINES (Phase 3) */}
        {activeTab === "deadlines" &&
          (blocker ?? (
            <div className="space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p
                  role="status"
                  aria-atomic="true"
                  className="tabular-nums text-[14px] text-muted-foreground"
                >
                  {deadlines.filter((d) => !d.completed).length} upcoming deadlines sorted by urgency
                </p>

                <div className="inline-flex rounded-md border border-border bg-subtle p-1">
                  <button
                    type="button"
                    aria-pressed={deadlineFilter === "active"}
                    onClick={() => setDeadlineFilter("active")}
                    className={cn(
                      "min-h-12 min-w-[76px] rounded-sm px-3 text-[13px] font-medium",
                      deadlineFilter === "active"
                        ? "border border-border bg-card text-foreground"
                        : "text-muted-foreground hover:text-foreground",
                    )}
                  >
                    Pending
                  </button>
                  <button
                    type="button"
                    aria-pressed={deadlineFilter === "all"}
                    onClick={() => setDeadlineFilter("all")}
                    className={cn(
                      "min-h-12 min-w-[68px] rounded-sm px-3 text-[13px] font-medium",
                      deadlineFilter === "all"
                        ? "border border-border bg-card text-foreground"
                        : "text-muted-foreground hover:text-foreground",
                    )}
                  >
                    All ({deadlines.length})
                  </button>
                </div>
              </div>

              {visibleDeadlines.length === 0 ? (
                <StateSurface
                  variant="empty"
                  title="No pending deadlines"
                  description="All extracted deadlines are checked off. Switch to All to review or undo completed items."
                  actionLabel="Show all deadlines"
                  onAction={() => setDeadlineFilter("all")}
                />
              ) : (
                <div className="space-y-5">
                  {BUCKET_META.map(({ key, label }) => {
                    const items = visibleDeadlines.filter((d) => d.bucket === key);
                    if (items.length === 0) return null;
                    return (
                      <section key={key} className="space-y-2.5">
                        <h2 className="font-display text-[15px] font-semibold text-foreground">
                          {label}
                        </h2>
                        <div className="space-y-2.5">
                          {items.map((item) => (
                            <DeadlineRow
                              key={item.id}
                              item={item}
                              onToggleDone={handleToggleDeadline}
                            />
                          ))}
                        </div>
                      </section>
                    );
                  })}
                </div>
              )}
            </div>
          ))}

        {/* LINKS (Phase 2) */}
        {activeTab === "links" &&
          (blocker ?? (
            <div className="space-y-4">
              <div className="space-y-3">
                <div className="relative">
                  <MagnifyingGlass
                    size={20}
                    weight="regular"
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-muted-foreground"
                  />
                  <Input
                    type="search"
                    value={linkQuery}
                    onChange={(e) => setLinkQuery(e.target.value)}
                    placeholder="Search links, PDFs, subjects, or senders"
                    aria-label="Search captured links and file notices"
                    className="pl-11 pr-12"
                  />
                  {linkQuery && (
                    <button
                      type="button"
                      onClick={() => setLinkQuery("")}
                      aria-label="Clear search"
                      className="gc-press absolute right-0 top-0 inline-flex h-12 w-12 items-center justify-center rounded-sm text-muted-foreground hover:text-foreground"
                    >
                      <X size={18} weight="regular" aria-hidden="true" />
                    </button>
                  )}
                </div>

                <div className="flex flex-wrap gap-2" role="group" aria-label="Filter links by subject">
                  {linkSubjects.map((subject) => (
                    <button
                      key={subject}
                      type="button"
                      aria-pressed={linkSubjectFilter === subject}
                      onClick={() => setLinkSubjectFilter(subject)}
                      className={cn(
                        "gc-press min-h-12 min-w-12 rounded-sm border px-3.5 text-[13px] font-medium",
                        linkSubjectFilter === subject
                          ? "border-primary bg-primary-soft text-primary-soft-foreground"
                          : "border-border bg-card text-muted-foreground hover:border-border-strong hover:text-foreground",
                      )}
                    >
                      {subject}
                    </button>
                  ))}
                </div>
              </div>

              <p
                role="status"
                aria-atomic="true"
                className="tabular-nums text-[13px] font-medium text-muted-foreground"
              >
                {filteredLinks.length} {filteredLinks.length === 1 ? "item" : "items"} found
              </p>

              {filteredLinks.length === 0 ? (
                <StateSurface
                  variant="empty"
                  title={
                    linkQuery
                      ? `No links match "${linkQuery}"`
                      : "No links captured yet"
                  }
                  description="Try a different keyword or reset the subject filter."
                  actionLabel="Clear filters"
                  onAction={() => {
                    setLinkQuery("");
                    setLinkSubjectFilter("All");
                  }}
                />
              ) : (
                <div className="space-y-3">
                  {filteredLinks.map((item) => (
                    <LinkNoticeRow
                      key={item.id}
                      item={item}
                      onNotify={showToast}
                    />
                  ))}
                </div>
              )}
            </div>
          ))}

        {/* GROUPS (Phase 1) */}
        {activeTab === "groups" &&
          (blocker ?? (
            <div className="space-y-4">
              <p className="max-w-[64ch] text-[14px] leading-5 text-muted-foreground">
                Detected WhatsApp groups start off by default. Turn on only the ones you want saved, and tag each with a subject.
              </p>

              {groups.length === 0 ? (
                <StateSurface
                  variant="empty"
                  title="No groups detected yet"
                  description="Once notification access is on and a WhatsApp group posts a notification, it appears here turned off until you enable it."
                  actionLabel="Reset sample groups"
                  onAction={handleResetDemo}
                />
              ) : (
                <div className="space-y-3">
                  {groups.map((group) => (
                    <GroupPickerCard
                      key={group.id}
                      group={group}
                      onToggleWatched={handleToggleWatched}
                      onUpdateSubject={handleUpdateSubject}
                      onViewMessages={handleViewGroupMessages}
                    />
                  ))}
                </div>
              )}
            </div>
          ))}

        {/* SETUP (Phase 1 + Phase 2 Side Panel card) */}
        {activeTab === "setup" &&
          (scenario === "loading" ? (
            <StateSurface variant="loading" />
          ) : scenario === "error" ? (
            <StateSurface
              variant="error"
              actionLabel="Retry"
              onAction={() => setScenario("normal")}
            />
          ) : (
            <PermissionStatusCard
              isGranted={effectiveGranted}
              statusBanner={statusBanner}
              sidePanelEnabled={sidePanelState.enabled}
              showPhase1Only={showPhase1Only}
              onToggleGranted={() => {
                if (scenario === "permission-denied") {
                  setScenario("normal");
                  setAccessGranted(true);
                  showToast("Notification access simulated as granted");
                } else {
                  setAccessGranted((prev) => !prev);
                  showToast(
                    accessGranted
                      ? "Simulated revoking notification access"
                      : "Notification access granted",
                  );
                }
              }}
              onOpenAppInfo={() =>
                showToast(
                  "On Android, this opens Settings > Apps > Group Chaos > Allow restricted settings.",
                )
              }
              onDismissBanner={() => setStatusBanner(null)}
              onDeleteAllData={handleDeleteAllData}
              onToggleSidePanel={(enabled) => {
                setSidePanelState((prev) => ({ ...prev, enabled }));
                showToast(
                  enabled
                    ? "Floating side panel tab enabled"
                    : "Floating side panel stopped and removed",
                );
              }}
              onOpenSidePanelPreview={() => setSidePanelModalOpen(true)}
            />
          ))}
      </AppShell>

      {/* Interactive WhatsApp Floating Side Panel Modal */}
      <FloatingSidePanelModal
        open={sidePanelModalOpen}
        onOpenChange={setSidePanelModalOpen}
        panelState={sidePanelState}
        onUpdatePanelState={setSidePanelState}
        shifts={shifts}
        messages={messages}
      />

      {/* Lightweight live toast status bar (top-docked below header so it never collides with bottom nav or modals) */}
      {toastMsg && (
        <div
          role="status"
          aria-live="polite"
          style={{ boxShadow: "var(--gc-shadow-floating)" }}
          className="pointer-events-none fixed left-1/2 top-[calc(var(--header-h)+10px+env(safe-area-inset-top))] z-40 w-[min(calc(100vw-32px),420px)] -translate-x-1/2 rounded-md border border-border-strong bg-foreground px-4 py-2.5 text-[13px] font-medium text-background lg:bottom-6 lg:top-auto"
        >
          {toastMsg}
        </div>
      )}
    </>
  );
}
