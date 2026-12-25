import { useState } from "react";
import { ChatText, Tag } from "@phosphor-icons/react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import type { GroupItem } from "@/data/mockData";
import { formatCapturedAt } from "@/lib/utils";

interface GroupPickerCardProps {
  group: GroupItem;
  onToggleWatched: (id: string, watched: boolean) => void;
  onUpdateSubject: (id: string, subject: string) => void;
  onViewMessages: (id: string) => void;
}

export function GroupPickerCard({
  group,
  onToggleWatched,
  onUpdateSubject,
  onViewMessages,
}: GroupPickerCardProps) {
  const [dialogOpen, setDialogOpen] = useState(false);
  const [draftSubject, setDraftSubject] = useState(group.subject);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  function openEditor() {
    setDraftSubject(group.subject);
    setErrorMsg(null);
    setDialogOpen(true);
  }

  function handleSave() {
    const trimmed = draftSubject.trim();
    if (trimmed.length > 16) {
      setErrorMsg("Keep subject tags to 16 characters or fewer.");
      return;
    }
    onUpdateSubject(group.id, trimmed);
    setDialogOpen(false);
  }

  return (
    <>
      <article className="rounded-lg border border-border bg-card p-4 transition-colors duration-150 hover:border-border-strong">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0 flex-1 space-y-1">
            <h3 className="font-display text-[16px] font-semibold leading-[22px] tracking-[-0.01em] text-foreground">
              {group.groupName}
            </h3>
            <p
              className={
                group.isWatched
                  ? "text-[13px] font-medium text-ok-foreground"
                  : "text-[13px] text-muted-foreground"
              }
            >
              {group.isWatched
                ? "Watching new notifications"
                : "Off, messages ignored"}
            </p>
            <p className="tabular-nums text-[12px] text-muted-foreground">
              Last captured at: {formatCapturedAt(group.lastCapturedAt)}
            </p>
          </div>

          <Switch
            checked={group.isWatched}
            onCheckedChange={(checked) => onToggleWatched(group.id, checked)}
            aria-label={`Watch ${group.groupName}`}
          />
        </div>

        <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-2.5">
          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" size="sm" onClick={openEditor}>
              <Tag size={16} weight="regular" aria-hidden="true" />
              {group.subject ? `Subject: ${group.subject}` : "Tag subject"}
            </Button>
            {group.isWatched && (
              <Badge variant="neutral" className="tabular-nums">
                {group.messageCount} saved
              </Badge>
            )}
          </div>

          <Button
            variant="ghost"
            size="sm"
            onClick={() => onViewMessages(group.id)}
            className="text-primary-text"
          >
            <ChatText size={16} weight="regular" aria-hidden="true" />
            Messages
          </Button>
        </div>
      </article>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Subject tag</DialogTitle>
            <DialogDescription>
              Label {group.groupName} so updates group cleanly across tabs. Leave blank to clear.
            </DialogDescription>
          </DialogHeader>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              handleSave();
            }}
            className="space-y-2"
          >
            <label
              htmlFor={`subject-input-${group.id}`}
              className="block text-[14px] font-medium text-foreground"
            >
              Subject (e.g. DBMS, OS, Math)
            </label>
            <Input
              id={`subject-input-${group.id}`}
              value={draftSubject}
              onChange={(e) => {
                setDraftSubject(e.target.value);
                if (errorMsg) setErrorMsg(null);
              }}
              placeholder="DBMS"
              autoComplete="off"
              aria-invalid={Boolean(errorMsg)}
              aria-describedby={errorMsg ? `subject-err-${group.id}` : undefined}
            />
            {errorMsg && (
              <p
                id={`subject-err-${group.id}`}
                role="alert"
                className="text-[13px] font-medium text-urgent-foreground"
              >
                {errorMsg}
              </p>
            )}

            <DialogFooter className="pt-3">
              <Button variant="outline" onClick={() => setDialogOpen(false)}>
                Cancel
              </Button>
              <Button type="submit">Save tag</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </>
  );
}
