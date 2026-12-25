import {
  ArrowCounterClockwise,
  Moon,
  SlidersHorizontal,
  Sun,
} from "@phosphor-icons/react";
import { Button } from "@/components/ui/button";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { Switch } from "@/components/ui/switch";
import type { DemoScenario } from "@/data/mockData";
import { cn } from "@/lib/utils";

interface PrototypeControlsProps {
  scenario: DemoScenario;
  onScenarioChange: (scenario: DemoScenario) => void;
  showPhase1Only: boolean;
  onTogglePhase1Only: (val: boolean) => void;
  isDark: boolean;
  onToggleTheme: () => void;
  onResetDemo: () => void;
}

const SCENARIOS: Array<{ id: DemoScenario; label: string }> = [
  { id: "normal", label: "Normal" },
  { id: "loading", label: "Loading" },
  { id: "empty", label: "Empty" },
  { id: "error", label: "Error" },
  { id: "permission-denied", label: "No access" },
];

export function PrototypeControls({
  scenario,
  onScenarioChange,
  showPhase1Only,
  onTogglePhase1Only,
  isDark,
  onToggleTheme,
  onResetDemo,
}: PrototypeControlsProps) {
  return (
    <Popover>
      <PopoverTrigger asChild>
        <Button
          variant="outline"
          size="sm"
          aria-label="Open prototype state controls"
          className="min-w-12 border-border px-3 hover:border-border-strong"
        >
          <SlidersHorizontal size={18} weight="regular" aria-hidden="true" />
          <span className="hidden sm:inline">States</span>
        </Button>
      </PopoverTrigger>
      <PopoverContent align="end" className="space-y-3.5">
        <div>
          <p className="font-display text-[14px] font-semibold text-foreground">
            Prototype state
          </p>
          <p className="text-[12px] text-muted-foreground">
            Inspect every screen state using fictional sample data.
          </p>
          <div className="mt-2.5 grid grid-cols-2 gap-1.5">
            {SCENARIOS.map((item) => (
              <button
                key={item.id}
                type="button"
                aria-pressed={scenario === item.id}
                onClick={() => onScenarioChange(item.id)}
                className={cn(
                  "gc-press min-h-12 rounded-sm border px-2.5 text-[13px] font-medium",
                  scenario === item.id
                    ? "border-primary bg-primary-soft text-primary-soft-foreground"
                    : "border-border bg-subtle text-foreground hover:border-border-strong",
                )}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>

        <div className="flex items-center justify-between gap-2 border-t border-border pt-2.5">
          <div className="min-w-0">
            <p className="text-[13px] font-medium text-foreground">
              Phase 1 scope only
            </p>
            <p className="text-[12px] text-muted-foreground">
              Compare with current Android APK
            </p>
          </div>
          <Switch
            checked={showPhase1Only}
            onCheckedChange={onTogglePhase1Only}
            aria-label="Show Phase 1 scope only"
          />
        </div>

        <div className="flex items-center gap-2 border-t border-border pt-2.5">
          <Button
            variant="outline"
            size="sm"
            onClick={onToggleTheme}
            className="flex-1"
          >
            {isDark ? (
              <Sun size={16} weight="regular" aria-hidden="true" />
            ) : (
              <Moon size={16} weight="regular" aria-hidden="true" />
            )}
            {isDark ? "Light mode" : "Dark mode"}
          </Button>
          <Button variant="ghost" size="sm" onClick={onResetDemo}>
            <ArrowCounterClockwise size={16} weight="regular" aria-hidden="true" />
            Reset
          </Button>
        </div>
      </PopoverContent>
    </Popover>
  );
}
