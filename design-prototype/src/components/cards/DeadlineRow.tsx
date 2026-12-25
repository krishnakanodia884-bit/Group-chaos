import { useState } from "react";
import { CaretDown, Check, Clock, WarningCircle } from "@phosphor-icons/react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from "@/components/ui/collapsible";
import type { DeadlineItem } from "@/data/mockData";
import { cn, formatCapturedAt } from "@/lib/utils";

interface DeadlineRowProps {
  item: DeadlineItem;
  onToggleDone: (id: string) => void;
}

export function DeadlineRow({ item, onToggleDone }: DeadlineRowProps) {
  const [open, setOpen] = useState(false);

  const railClass = item.completed
    ? "bg-border-strong"
    : item.bucket === "overdue"
      ? "bg-destructive"
      : item.bucket === "today"
        ? "bg-shift-rail"
        : item.bucket === "week"
          ? "bg-primary"
          : "bg-border-strong";

  const badgeVariant = item.completed
    ? "ok"
    : item.bucket === "overdue"
      ? "urgent"
      : item.bucket === "today"
        ? "shift"
        : item.bucket === "week"
          ? "primary"
          : "neutral";

  return (
    <article
      className={cn(
        "relative overflow-hidden rounded-lg border border-border bg-card transition-colors duration-150 hover:border-border-strong",
        item.completed && "bg-subtle/60",
      )}
    >
      <span
        aria-hidden="true"
        className={cn("absolute inset-y-0 left-0 w-[3px]", railClass)}
      />

      <div className="p-4 pl-[19px]">
        <div className="flex items-start gap-3">
          {/* 48px touch-target checkbox button */}
          <button
            type="button"
            onClick={() => onToggleDone(item.id)}
            aria-pressed={item.completed}
            aria-label={
              item.completed
                ? `Mark "${item.title}" as not done`
                : `Mark "${item.title}" as done`
            }
            className="gc-press -ml-2 -mt-2 inline-flex h-12 w-12 shrink-0 items-center justify-center rounded-md hover:bg-subtle"
          >
            <span
              className={cn(
                "flex h-6 w-6 items-center justify-center rounded-sm border-2 transition-colors duration-150",
                item.completed
                  ? "border-primary bg-primary text-primary-foreground"
                  : "border-border-strong bg-card",
              )}
              aria-hidden="true"
            >
              {item.completed && <Check size={15} weight="bold" />}
            </span>
          </button>

          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <Badge variant="neutral">{item.subject}</Badge>
              <Badge variant={badgeVariant} className="tabular-nums">
                {item.completed ? (
                  <Check size={13} weight="regular" aria-hidden="true" />
                ) : item.bucket === "overdue" ? (
                  <WarningCircle size={13} weight="regular" aria-hidden="true" />
                ) : (
                  <Clock size={13} weight="regular" aria-hidden="true" />
                )}
                {item.completed ? "Done" : item.countdown}
              </Badge>
            </div>

            <h3
              className={cn(
                "font-display mt-1.5 text-[16px] font-semibold leading-[22px] tracking-[-0.01em]",
                item.completed ? "text-muted-foreground line-through" : "text-foreground",
              )}
            >
              {item.title}
            </h3>

            <p className="tabular-nums mt-1 text-[14px] font-medium text-muted-foreground">
              {item.dueLabel}
            </p>
          </div>
        </div>

        <Collapsible open={open} onOpenChange={setOpen}>
          <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-2.5">
            <span className="truncate text-[13px] text-muted-foreground">
              {item.groupName}
            </span>
            <CollapsibleTrigger asChild>
              <Button
                variant="ghost"
                size="sm"
                aria-expanded={open}
                className="text-primary-text"
              >
                {open ? "Hide source" : "View source"}
                <CaretDown
                  size={15}
                  weight="regular"
                  aria-hidden="true"
                  className={cn(
                    "transition-transform duration-150",
                    open && "rotate-180",
                  )}
                />
              </Button>
            </CollapsibleTrigger>
          </div>

          <CollapsibleContent className="gc-collapsible">
            <div className="mt-2.5 rounded-md border border-border bg-subtle p-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-[13px] font-semibold text-foreground">
                  {item.sender}
                </span>
                <span className="tabular-nums text-[12px] text-muted-foreground">
                  Captured {formatCapturedAt(item.capturedAt)}
                </span>
              </div>
              <p className="mt-1.5 max-w-[64ch] text-[14px] leading-5 text-foreground">
                {item.sourceMessage}
              </p>
            </div>
          </CollapsibleContent>
        </Collapsible>
      </div>
    </article>
  );
}
