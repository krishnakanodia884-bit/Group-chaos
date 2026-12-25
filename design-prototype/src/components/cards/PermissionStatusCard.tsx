import {
  CheckCircle,
  LockSimple,
  ShieldCheck,
  SidebarSimple,
  Trash,
  WarningCircle,
} from "@phosphor-icons/react";
import { PhaseBadge } from "@/components/layout/PhaseBadge";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Switch } from "@/components/ui/switch";
import { cn } from "@/lib/utils";

interface PermissionStatusCardProps {
  isGranted: boolean;
  statusBanner: string | null;
  sidePanelEnabled: boolean;
  showPhase1Only: boolean;
  onToggleGranted: () => void;
  onOpenAppInfo: () => void;
  onDismissBanner: () => void;
  onDeleteAllData: () => void;
  onToggleSidePanel: (enabled: boolean) => void;
  onOpenSidePanelPreview: () => void;
}

export function PermissionStatusCard({
  isGranted,
  statusBanner,
  sidePanelEnabled,
  showPhase1Only,
  onToggleGranted,
  onOpenAppInfo,
  onDismissBanner,
  onDeleteAllData,
  onToggleSidePanel,
  onOpenSidePanelPreview,
}: PermissionStatusCardProps) {
  return (
    <div className="space-y-4">
      {/* Phase 1: Notification Access */}
      <section
        className={cn(
          "relative overflow-hidden rounded-lg border p-4 pl-[19px] sm:p-5 sm:pl-[23px]",
          isGranted
            ? "border-border bg-ok-soft"
            : "border-destructive/60 bg-urgent-soft",
        )}
      >
        <span
          aria-hidden="true"
          className={cn(
            "absolute inset-y-0 left-0 w-[3px]",
            isGranted ? "bg-ok-rail" : "bg-destructive",
          )}
        />

        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            {isGranted ? (
              <ShieldCheck
                size={22}
                weight="regular"
                className="text-ok-foreground"
                aria-hidden="true"
              />
            ) : (
              <WarningCircle
                size={22}
                weight="regular"
                className="text-urgent-foreground"
                aria-hidden="true"
              />
            )}
            <h2
              className={cn(
                "font-display text-[17px] font-semibold leading-6 tracking-[-0.01em]",
                isGranted ? "text-ok-foreground" : "text-urgent-foreground",
              )}
            >
              {isGranted
                ? "Notification access: Granted"
                : "Notification access: Not granted"}
            </h2>
          </div>
          <Badge
            variant={isGranted ? "ok" : "urgent"}
            className={cn(
              "bg-card",
              isGranted ? "border border-ok-rail/40" : "border border-destructive/40",
            )}
          >
            {isGranted ? "Healthy" : "Action needed"}
          </Badge>
        </div>

        <p
          className={cn(
            "mt-2 max-w-[62ch] text-[14px] leading-5",
            isGranted ? "text-ok-foreground" : "text-urgent-foreground",
          )}
        >
          {isGranted
            ? "Group Chaos can detect WhatsApp group notifications. Only groups you turn on in Groups are saved locally."
            : "Turn on notification access so Group Chaos can read incoming WhatsApp group notifications. No internet permission is requested."}
        </p>

        <div className="mt-3.5 flex flex-wrap gap-2">
          <Button
            variant={isGranted ? "outline" : "destructive"}
            onClick={onToggleGranted}
          >
            {isGranted
              ? "Simulate revoking access"
              : "Open notification access settings"}
          </Button>
          {!isGranted && (
            <Button variant="outline" onClick={onOpenAppInfo}>
              Open App Info
            </Button>
          )}
        </div>

        {!isGranted && (
          <p className="mt-3 rounded-md border border-border bg-card p-3 text-[13px] leading-5 text-foreground">
            Tip for sideloaded APKs on Android 13+: if the notification toggle is greyed out, open App Info, tap the 3-dot menu, and choose Allow restricted settings.
          </p>
        )}
      </section>

      {/* Phase 1: Capture Health & Local Storage */}
      <section className="rounded-lg border border-border bg-card p-4 sm:p-5">
        <div className="flex items-center gap-2">
          <LockSimple
            size={20}
            weight="regular"
            className="text-foreground"
            aria-hidden="true"
          />
          <h2 className="font-display text-[17px] font-semibold leading-6 tracking-[-0.01em] text-foreground">
            Local storage and privacy
          </h2>
        </div>

        <dl className="mt-3 grid gap-2.5 sm:grid-cols-2">
          <div className="rounded-md border border-border bg-subtle p-3">
            <dt className="text-[12px] font-medium text-muted-foreground">
              Package scope
            </dt>
            <dd className="mt-0.5 font-mono text-[13px] font-medium text-foreground">
              com.whatsapp
            </dd>
          </div>
          <div className="rounded-md border border-border bg-subtle p-3">
            <dt className="text-[12px] font-medium text-muted-foreground">
              Auto-cleanup window
            </dt>
            <dd className="tabular-nums mt-0.5 text-[14px] font-semibold text-foreground">
              72 hours on device
            </dd>
          </div>
        </dl>

        <ul className="mt-3 space-y-1.5 text-[14px] leading-5 text-muted-foreground">
          <li className="flex items-start gap-2">
            <CheckCircle
              size={18}
              weight="regular"
              className="mt-0.5 shrink-0 text-ok-rail"
              aria-hidden="true"
            />
            No internet permission in Phase 1 and cloud backups are disabled.
          </li>
          <li className="flex items-start gap-2">
            <CheckCircle
              size={18}
              weight="regular"
              className="mt-0.5 shrink-0 text-ok-rail"
              aria-hidden="true"
            />
            Duplicates are blocked using a local SHA-256 hash per message.
          </li>
        </ul>

        <p className="mt-3 rounded-md border border-border bg-subtle/70 p-3 text-[13px] leading-5 text-muted-foreground">
          Known limit: chats muted in WhatsApp, chats already open, or messages read on another device may not emit a notification. Silenced (not disabled) notifications are still captured.
        </p>

        <div className="mt-4 flex flex-wrap items-center gap-2">
          <AlertDialog>
            <AlertDialogTrigger asChild>
              <Button variant="destructive-outline">
                <Trash size={18} weight="regular" aria-hidden="true" />
                Delete all data
              </Button>
            </AlertDialogTrigger>
            <AlertDialogContent>
              <AlertDialogHeader>
                <AlertDialogTitle>Delete all data?</AlertDialogTitle>
                <AlertDialogDescription>
                  This permanently removes every detected group, subject tag, saved message, and extracted card stored in this app.
                </AlertDialogDescription>
              </AlertDialogHeader>
              <AlertDialogFooter>
                <AlertDialogCancel>Cancel</AlertDialogCancel>
                <AlertDialogAction destructive onClick={onDeleteAllData}>
                  Delete all
                </AlertDialogAction>
              </AlertDialogFooter>
            </AlertDialogContent>
          </AlertDialog>
        </div>

        {statusBanner && (
          <div
            role="status"
            aria-live="polite"
            className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-md border border-border bg-primary-soft px-3 py-2 text-[13px] font-medium text-primary-soft-foreground"
          >
            <span>{statusBanner}</span>
            <Button
              variant="ghost"
              size="sm"
              onClick={onDismissBanner}
              className="text-primary-soft-foreground"
            >
              Dismiss
            </Button>
          </div>
        )}
      </section>

      {/* Phase 2: Floating Side Panel setup & vivo Y300 checklist */}
      {!showPhase1Only && (
        <section className="rounded-lg border border-border bg-card p-4 sm:p-5">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <SidebarSimple
                  size={20}
                  weight="regular"
                  className="text-foreground"
                  aria-hidden="true"
                />
                <h2 className="font-display text-[17px] font-semibold leading-6 tracking-[-0.01em] text-foreground">
                  Floating side panel
                </h2>
                <PhaseBadge phase={2} />
              </div>
              <p className="max-w-[58ch] text-[14px] leading-5 text-muted-foreground">
                Optional edge tab that floats over WhatsApp so you can glance at watched updates without leaving chat. Off by default.
              </p>
            </div>

            <Switch
              checked={sidePanelEnabled}
              onCheckedChange={onToggleSidePanel}
              aria-label="Enable floating side panel preview"
            />
          </div>

          <div className="mt-3 space-y-2 rounded-md border border-border bg-subtle p-3.5 text-[13px] leading-5 text-foreground">
            <p className="font-semibold">
              Permissions required on Android (explained before prompting)
            </p>
            <ul className="space-y-1 text-muted-foreground">
              <li>
                <span className="font-mono text-[12px] text-foreground">SYSTEM_ALERT_WINDOW</span>{" "}
                lets the small edge tab draw over WhatsApp.
              </li>
              <li>
                <span className="font-mono text-[12px] text-foreground">FOREGROUND_SERVICE_SPECIAL_USE</span>{" "}
                keeps the panel toggleable from your screen.
              </li>
              <li>
                <span className="font-mono text-[12px] text-foreground">POST_NOTIFICATIONS</span>{" "}
                shows the ongoing service notification on Android 13+.
              </li>
            </ul>
            <p className="pt-1 text-muted-foreground">
              Message text stays hidden on the lock screen. No accessibility service or WhatsApp screen reading is used. If denied, the rest of the app keeps working.
            </p>
          </div>

          <div className="mt-3 rounded-md border border-border bg-card p-3.5">
            <h3 className="text-[14px] font-semibold text-foreground">
              vivo Y300 checklist
            </h3>
            <ol className="mt-1.5 list-decimal space-y-1 pl-5 text-[13px] leading-5 text-muted-foreground">
              <li>Settings, Apps, Group Chaos: allow Floating windows.</li>
              <li>Enable Autostart so the tab returns after reboot.</li>
              <li>Battery, Background power: choose High background power usage.</li>
            </ol>
          </div>

          <div className="mt-3.5 flex flex-wrap gap-2">
            <Button
              variant="secondary"
              onClick={onOpenSidePanelPreview}
            >
              <SidebarSimple size={18} weight="regular" aria-hidden="true" />
              Preview floating side panel
            </Button>
          </div>
        </section>
      )}
    </div>
  );
}
