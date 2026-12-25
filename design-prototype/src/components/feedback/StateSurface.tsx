import {
  ArrowClockwise,
  ShieldWarning,
  Tray,
  WarningCircle,
} from "@phosphor-icons/react";
import { Button } from "@/components/ui/button";

interface StateSurfaceProps {
  variant: "loading" | "empty" | "error" | "permission-denied";
  title?: string;
  description?: string;
  actionLabel?: string;
  onAction?: () => void;
  secondaryLabel?: string;
  onSecondaryAction?: () => void;
}

export function StateSurface({
  variant,
  title,
  description,
  actionLabel,
  onAction,
  secondaryLabel,
  onSecondaryAction,
}: StateSurfaceProps) {
  if (variant === "loading") {
    return (
      <div
        role="status"
        aria-live="polite"
        aria-label="Loading updates"
        className="space-y-3"
      >
        <span className="sr-only">Loading updates from local storage.</span>
        {[0, 1, 2].map((i) => (
          <div
            key={i}
            className="rounded-lg border border-border bg-card p-4"
            aria-hidden="true"
          >
            <div className="flex items-center justify-between gap-4">
              <div className="gc-skeleton h-4 w-28 rounded-sm" />
              <div className="gc-skeleton h-5 w-16 rounded-sm" />
            </div>
            <div className="gc-skeleton mt-3 h-6 w-48 rounded-sm" />
            <div className="gc-skeleton mt-2.5 h-10 w-full rounded-sm" />
            <div className="mt-3 flex items-center justify-between gap-4">
              <div className="gc-skeleton h-3.5 w-32 rounded-sm" />
              <div className="gc-skeleton h-3.5 w-20 rounded-sm" />
            </div>
          </div>
        ))}
      </div>
    );
  }

  const isDenied = variant === "permission-denied";
  const isError = variant === "error";

  const Icon = isDenied ? ShieldWarning : isError ? WarningCircle : Tray;
  const accentClasses = isDenied || isError
    ? "bg-urgent-soft text-urgent-foreground"
    : "bg-subtle text-muted-foreground";

  const defaultTitle = isDenied
    ? "Notification access is off"
    : isError
      ? "Could not read local updates"
      : "Nothing captured yet";

  const defaultDesc = isDenied
    ? "Turn on notification access in Setup so Group Chaos can detect WhatsApp group messages. Everything stays on this phone with no internet permission."
    : isError
      ? "Local storage did not respond while loading saved messages. Try again to reload the list."
      : "Turn on a group switch in Groups to start capturing new messages here. Auto-cleanup removes text after 72 hours.";

  return (
    <section
      role={isError || isDenied ? "alert" : "status"}
      className="rounded-lg border border-border bg-card p-5 sm:p-6"
    >
      <div className="flex items-start gap-3.5">
        <div
          className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-md ${accentClasses}`}
          aria-hidden="true"
        >
          <Icon size={22} weight="regular" />
        </div>
        <div className="min-w-0 flex-1 space-y-1.5">
          <h2 className="font-display text-[17px] font-semibold leading-6 tracking-[-0.01em] text-foreground">
            {title ?? defaultTitle}
          </h2>
          <p className="max-w-[60ch] text-[14px] leading-5 text-muted-foreground">
            {description ?? defaultDesc}
          </p>
          {(actionLabel || secondaryLabel) && (
            <div className="flex flex-wrap gap-2 pt-2.5">
              {actionLabel && onAction && (
                <Button
                  variant={isDenied || isError ? "default" : "secondary"}
                  onClick={onAction}
                >
                  {isError && (
                    <ArrowClockwise size={18} weight="regular" aria-hidden="true" />
                  )}
                  {actionLabel}
                </Button>
              )}
              {secondaryLabel && onSecondaryAction && (
                <Button variant="outline" onClick={onSecondaryAction}>
                  {secondaryLabel}
                </Button>
              )}
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
