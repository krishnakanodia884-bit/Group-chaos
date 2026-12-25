import { useState } from "react";
import {
  ArrowCounterClockwise,
  ArrowRight,
  CaretDown,
  Check,
  MapPin,
  Prohibit,
  Question,
  WarningCircle,
} from "@phosphor-icons/react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from "@/components/ui/collapsible";
import type { ShiftUpdate } from "@/data/mockData";
import { cn, formatCapturedAt } from "@/lib/utils";

interface RevisionTicketProps {
  shift: ShiftUpdate;
  onConfirmOption: (id: string, option: string) => void;
  onToggleResolved: (id: string) => void;
  onDismissReview: (id: string) => void;
  onRestore: (id: string) => void;
}

export function RevisionTicket({
  shift,
  onConfirmOption,
  onToggleResolved,
  onDismissReview,
  onRestore,
}: RevisionTicketProps) {
  const [sourceOpen, setSourceOpen] = useState(false);

  const railColor = shift.dismissed || shift.resolved
    ? "bg-border-strong"
    : shift.kind === "cancelled"
      ? "bg-destructive"
      : shift.kind === "review"
        ? "bg-primary"
        : "bg-shift-rail";

  const statusVariant = shift.dismissed || shift.resolved
    ? "neutral"
    : shift.kind === "cancelled"
      ? "urgent"
      : shift.kind === "review"
        ? "primary"
        : "shift";

  const StatusIcon = shift.resolved
    ? Check
    : shift.kind === "cancelled"
      ? Prohibit
      : shift.kind === "review"
        ? Question
        : shift.kind === "venue"
          ? MapPin
          : WarningCircle;

  const isMuted = Boolean(shift.resolved || shift.dismissed);

  return (
    <article
      className={cn(
        "relative overflow-hidden rounded-lg border border-border bg-card transition-colors duration-150 hover:border-border-strong",
        isMuted && "bg-subtle/60",
      )}
    >
      <span
        aria-hidden="true"
        className={cn("absolute inset-y-0 left-0 w-[3px]", railColor)}
      />

      <div className="p-4 pl-[19px]">
        {/* Top metadata row: subject + window on left, semantic status badge on right */}
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant="neutral">{shift.subject}</Badge>
            <span className="text-[12px] font-medium text-muted-foreground">
              {shift.windowLabel}
            </span>
          </div>
          <Badge variant={statusVariant}>
            <StatusIcon size={13} weight="regular" aria-hidden="true" />
            {shift.dismissed
              ? "Marked not a shift"
              : shift.resolved
                ? shift.confirmedOption
                  ? `Confirmed: ${shift.confirmedOption}`
                  : "Acknowledged"
                : shift.statusLabel}
          </Badge>
        </div>

        {/* Title */}
        <h3
          className={cn(
            "font-display mt-2 text-[17px] font-semibold leading-[22px] tracking-[-0.01em]",
            isMuted ? "text-muted-foreground" : "text-foreground",
          )}
        >
          {shift.title}
        </h3>

        {/* Signature Revision Ticket diff block */}
        {!shift.dismissed && (
          <div
            className={cn(
              "mt-3 space-y-2 rounded-md border border-border px-3 py-2.5",
              shift.kind === "cancelled" && !isMuted
                ? "bg-urgent-soft/60"
                : shift.kind === "review" && !isMuted
                  ? "bg-primary-soft/50"
                  : !isMuted
                    ? "bg-shift-soft/60"
                    : "bg-card",
            )}
          >
            {shift.diffs.map((diff) => {
              const newValueDisplay =
                shift.confirmedOption && diff.label === "Venue"
                  ? shift.confirmedOption
                  : diff.newValue;
              return (
                <div
                  key={diff.label}
                  className="grid grid-cols-[48px_1fr] items-baseline gap-2"
                >
                  <span className="text-[12px] font-medium text-muted-foreground">
                    {diff.label}
                  </span>
                  <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                    <span className="tabular-nums text-[14px] text-muted-foreground line-through decoration-1">
                      {diff.oldValue}
                    </span>
                    <ArrowRight
                      size={16}
                      weight="regular"
                      className="shrink-0 text-muted-foreground"
                      aria-label="changed to"
                    />
                    <span
                      className={cn(
                        "font-display tabular-nums text-[17px] font-bold leading-5 tracking-[-0.015em]",
                        isMuted ? "text-muted-foreground" : "text-foreground",
                      )}
                    >
                      {newValueDisplay}
                    </span>
                  </div>
                </div>
              );
            })}
          </div>
        )}

        {/* Short helper summary */}
        <p className="mt-2.5 max-w-[64ch] text-[14px] leading-5 text-muted-foreground">
          {shift.summary}
        </p>

        {/* Unsure confirmation actions (Phase 3 "ask me when unsure") */}
        {shift.kind === "review" && !shift.resolved && !shift.dismissed && shift.reviewOptions && (
          <div className="mt-3 grid grid-cols-2 gap-2 sm:flex sm:flex-wrap">
            {shift.reviewOptions.map((opt) => (
              <Button
                key={opt}
                variant="secondary"
                size="sm"
                onClick={() => onConfirmOption(shift.id, opt)}
                className="w-full sm:w-auto"
              >
                Confirm {opt}
              </Button>
            ))}
            <Button
              variant="outline"
              size="sm"
              onClick={() => onDismissReview(shift.id)}
              className="col-span-2 w-full sm:col-span-1 sm:w-auto"
            >
              Not a shift
            </Button>
          </div>
        )}

        {/* Footer: source group + timestamp + collapsible source + ack/undo */}
        <Collapsible open={sourceOpen} onOpenChange={setSourceOpen}>
          <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-2.5">
            <div className="flex min-w-0 flex-col">
              <span className="truncate text-[13px] font-medium text-foreground">
                {shift.groupName}
              </span>
              <span className="tabular-nums text-[12px] text-muted-foreground">
                Captured {formatCapturedAt(shift.capturedAt)}
              </span>
            </div>

            <div className="flex items-center gap-2 sm:ml-auto">
              {isMuted ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => onRestore(shift.id)}
                >
                  <ArrowCounterClockwise
                    size={16}
                    weight="regular"
                    aria-hidden="true"
                  />
                  Undo
                </Button>
              ) : shift.kind !== "review" ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => onToggleResolved(shift.id)}
                  aria-label={`Mark ${shift.title} as acknowledged`}
                >
                  <Check size={16} weight="regular" aria-hidden="true" />
                  Got it
                </Button>
              ) : null}

              <CollapsibleTrigger asChild>
                <Button
                  variant="ghost"
                  size="sm"
                  aria-expanded={sourceOpen}
                  className="text-primary-text"
                >
                  {sourceOpen ? "Hide source" : "View source"}
                  <CaretDown
                    size={15}
                    weight="regular"
                    aria-hidden="true"
                    className={cn(
                      "transition-transform duration-150",
                      sourceOpen && "rotate-180",
                    )}
                  />
                </Button>
              </CollapsibleTrigger>
            </div>
          </div>

          <CollapsibleContent className="gc-collapsible">
            <div className="mt-2.5 rounded-md border border-border bg-subtle p-3">
              <div className="flex items-center justify-between gap-2">
                <span className="text-[13px] font-semibold text-foreground">
                  {shift.sender}
                </span>
                <span className="font-mono text-[12px] text-muted-foreground">
                  sha256: {shift.dedupeHash.slice(0, 8)}
                </span>
              </div>
              <p className="mt-1.5 max-w-[64ch] text-[14px] leading-5 text-foreground">
                {shift.sourceMessage}
              </p>
            </div>
          </CollapsibleContent>
        </Collapsible>
      </div>
    </article>
  );
}
