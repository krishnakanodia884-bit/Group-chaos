import type { ReactNode } from "react";
import {
  CalendarBlank,
  ClockCountdown,
  LinkSimple,
  Moon,
  ShieldCheck,
  SidebarSimple,
  Sun,
  UsersThree,
} from "@phosphor-icons/react";
import { PhaseBadge } from "@/components/layout/PhaseBadge";
import { PrototypeControls } from "@/components/layout/PrototypeControls";
import { Button } from "@/components/ui/button";
import type { AppTab, DemoScenario } from "@/data/mockData";
import { cn } from "@/lib/utils";

interface NavItem {
  id: AppTab;
  label: string;
  phase?: 2 | 3;
  Icon: typeof CalendarBlank;
}

const NAV_ITEMS: NavItem[] = [
  { id: "today", label: "Today", phase: 3, Icon: CalendarBlank },
  { id: "deadlines", label: "Deadlines", phase: 3, Icon: ClockCountdown },
  { id: "links", label: "Links", phase: 2, Icon: LinkSimple },
  { id: "groups", label: "Groups", Icon: UsersThree },
  { id: "setup", label: "Setup", Icon: ShieldCheck },
];

interface AppShellProps {
  activeTab: AppTab;
  onSelectTab: (tab: AppTab) => void;
  title: string;
  titleBadge?: 2 | 3;
  isDark: boolean;
  onToggleTheme: () => void;
  scenario: DemoScenario;
  onScenarioChange: (scenario: DemoScenario) => void;
  showPhase1Only: boolean;
  onTogglePhase1Only: (val: boolean) => void;
  onOpenSidePanel: () => void;
  onResetDemo: () => void;
  rightRail?: ReactNode;
  children: ReactNode;
}

export function AppShell({
  activeTab,
  onSelectTab,
  title,
  titleBadge,
  isDark,
  onToggleTheme,
  scenario,
  onScenarioChange,
  showPhase1Only,
  onTogglePhase1Only,
  onOpenSidePanel,
  onResetDemo,
  rightRail,
  children,
}: AppShellProps) {
  const visibleNav = showPhase1Only
    ? NAV_ITEMS.filter((item) => item.id === "today" || item.id === "groups" || item.id === "setup")
    : NAV_ITEMS;

  return (
    <div className="min-h-dvh bg-background text-foreground lg:flex">
      {/* Desktop Left Navigation Rail */}
      <aside
        aria-label="Primary navigation"
        className="hidden lg:sticky lg:top-0 lg:flex lg:h-dvh lg:w-[240px] lg:shrink-0 lg:flex-col lg:border-r lg:border-border lg:bg-card lg:p-4"
      >
        <div className="px-2 pb-4 pt-1">
          <p className="font-display text-[19px] font-bold leading-6 tracking-[-0.02em] text-foreground">
            Group Chaos
          </p>
          <p className="mt-0.5 text-[12px] font-medium text-muted-foreground">
            Local-only design prototype
          </p>
        </div>

        <nav className="flex-1 space-y-1">
          {visibleNav.map(({ id, label, phase, Icon }) => {
            const selected = activeTab === id;
            const displayLabel = showPhase1Only && id === "today" ? "Messages" : label;
            return (
              <button
                key={id}
                type="button"
                onClick={() => onSelectTab(id)}
                aria-current={selected ? "page" : undefined}
                className={cn(
                  "gc-press flex min-h-12 w-full items-center justify-between gap-2 rounded-md px-3 text-[14px] font-medium",
                  selected
                    ? "bg-primary-soft text-primary-soft-foreground"
                    : "text-foreground hover:bg-subtle",
                )}
              >
                <span className="flex items-center gap-2.5">
                  <Icon
                    size={21}
                    weight={selected ? "fill" : "regular"}
                    aria-hidden="true"
                  />
                  {displayLabel}
                </span>
                {phase && !showPhase1Only && (
                  <span className="rounded-sm bg-future-soft px-1.5 py-0.5 text-[12px] font-medium leading-4 text-future-foreground">
                    P{phase}
                  </span>
                )}
              </button>
            );
          })}
        </nav>

        <div className="space-y-2 border-t border-border pt-3">
          {!showPhase1Only && (
            <Button
              variant="secondary"
              className="w-full justify-start"
              onClick={onOpenSidePanel}
            >
              <SidebarSimple size={18} weight="regular" aria-hidden="true" />
              Side panel preview
            </Button>
          )}
          <div className="flex items-center justify-between gap-2">
            <Button
              variant="outline"
              size="sm"
              onClick={onToggleTheme}
              aria-label={isDark ? "Switch to light mode" : "Switch to dark mode"}
              className="flex-1 justify-start"
            >
              {isDark ? (
                <Sun size={18} weight="regular" aria-hidden="true" />
              ) : (
                <Moon size={18} weight="regular" aria-hidden="true" />
              )}
              {isDark ? "Light" : "Dark"}
            </Button>
          </div>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Sticky Top Header */}
        <header
          style={{ paddingTop: "env(safe-area-inset-top)" }}
          className="sticky top-0 z-30 border-b border-border bg-card/95 backdrop-blur-sm"
        >
          <div className="mx-auto flex h-[56px] w-full max-w-[1160px] items-center justify-between gap-2 px-4 lg:px-8">
            <div className="flex min-w-0 items-center gap-2">
              <h1 className="font-display truncate text-[21px] font-bold leading-7 tracking-[-0.02em] text-foreground">
                {title}
              </h1>
              {titleBadge && !showPhase1Only && <PhaseBadge phase={titleBadge} />}
            </div>

            <div className="flex shrink-0 items-center gap-1.5">
              {!showPhase1Only && (
                <Button
                  variant="ghost"
                  size="icon"
                  onClick={onOpenSidePanel}
                  aria-label="Open floating side panel preview"
                  className="lg:hidden"
                >
                  <SidebarSimple size={22} weight="regular" aria-hidden="true" />
                </Button>
              )}
              <Button
                variant="ghost"
                size="icon"
                onClick={onToggleTheme}
                aria-label={isDark ? "Switch to light mode" : "Switch to dark mode"}
                className="lg:hidden"
              >
                {isDark ? (
                  <Sun size={22} weight="regular" aria-hidden="true" />
                ) : (
                  <Moon size={22} weight="regular" aria-hidden="true" />
                )}
              </Button>
              <PrototypeControls
                scenario={scenario}
                onScenarioChange={onScenarioChange}
                showPhase1Only={showPhase1Only}
                onTogglePhase1Only={onTogglePhase1Only}
                isDark={isDark}
                onToggleTheme={onToggleTheme}
                onResetDemo={onResetDemo}
              />
            </div>
          </div>
        </header>

        {/* Scrollable page body */}
        <main
          id="main-content"
          className="mx-auto flex w-full max-w-[1160px] flex-1 gap-8 px-4 pb-[calc(88px+env(safe-area-inset-bottom))] pt-4 lg:px-8 lg:pb-12 lg:pt-6"
        >
          <div className="min-w-0 flex-1 max-w-[760px]">{children}</div>
          {rightRail && (
            <aside className="hidden xl:block xl:w-[310px] xl:shrink-0">
              <div className="sticky top-[80px] space-y-4">{rightRail}</div>
            </aside>
          )}
        </main>
      </div>

      {/* Mobile Bottom Navigation Bar (max 5 items, >=48px targets) */}
      <nav
        aria-label="Bottom navigation"
        style={{ paddingBottom: "env(safe-area-inset-bottom)" }}
        className="fixed inset-x-0 bottom-0 z-30 border-t border-border bg-card lg:hidden"
      >
        <div
          className={cn(
            "grid h-[68px] w-full items-center px-1",
            visibleNav.length === 3 ? "grid-cols-3" : "grid-cols-5",
          )}
        >
          {visibleNav.map(({ id, label, Icon }) => {
            const selected = activeTab === id;
            const displayLabel = showPhase1Only && id === "today" ? "Messages" : label;
            return (
              <button
                key={id}
                type="button"
                onClick={() => onSelectTab(id)}
                aria-current={selected ? "page" : undefined}
                className="gc-press flex min-h-12 flex-col items-center justify-center gap-0.5 rounded-md px-0.5 py-1"
              >
                <span
                  className={cn(
                    "flex h-7 w-12 items-center justify-center rounded-full transition-colors duration-150",
                    selected
                      ? "bg-primary-soft text-primary-soft-foreground"
                      : "text-muted-foreground",
                  )}
                >
                  <Icon
                    size={21}
                    weight={selected ? "fill" : "regular"}
                    aria-hidden="true"
                  />
                </span>
                <span
                  className={cn(
                    "truncate text-[12px] leading-4",
                    selected
                      ? "font-semibold text-primary-text"
                      : "font-medium text-muted-foreground",
                  )}
                >
                  {displayLabel}
                </span>
              </button>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
