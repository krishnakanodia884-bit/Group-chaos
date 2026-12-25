import { useState } from "react";
import { CaretDown } from "@phosphor-icons/react";
import { Badge } from "@/components/ui/badge";
import {
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from "@/components/ui/collapsible";
import type { CapturedMessage, GroupItem } from "@/data/mockData";
import { cn, formatCapturedAt, formatShortTime } from "@/lib/utils";

interface GroupMessagesAccordionProps {
  group: GroupItem;
  messages: CapturedMessage[];
  defaultOpen?: boolean;
}

export function GroupMessagesAccordion({
  group,
  messages,
  defaultOpen = true,
}: GroupMessagesAccordionProps) {
  const [open, setOpen] = useState(defaultOpen);

  return (
    <section className="overflow-hidden rounded-lg border border-border bg-card">
      <Collapsible open={open} onOpenChange={setOpen}>
        <CollapsibleTrigger
          aria-expanded={open}
          className="gc-press flex min-h-14 w-full items-center justify-between gap-3 p-4 text-left hover:bg-subtle/60"
        >
          <div className="min-w-0 flex-1 space-y-1">
            <div className="flex flex-wrap items-center gap-2">
              <h3 className="font-display truncate text-[16px] font-semibold leading-[22px] tracking-[-0.01em] text-foreground">
                {group.groupName}
              </h3>
              {group.subject && <Badge variant="primary">{group.subject}</Badge>}
            </div>
            <p className="tabular-nums text-[12px] text-muted-foreground">
              Last captured at: {formatCapturedAt(group.lastCapturedAt)}
            </p>
          </div>

          <div className="flex shrink-0 items-center gap-1.5 text-[13px] font-medium text-primary-text">
            <span className="tabular-nums">
              {open ? "Hide" : `Show (${messages.length})`}
            </span>
            <CaretDown
              size={16}
              weight="regular"
              aria-hidden="true"
              className={cn(
                "transition-transform duration-150",
                open && "rotate-180",
              )}
            />
          </div>
        </CollapsibleTrigger>

        <CollapsibleContent className="gc-collapsible">
          <div className="border-t border-border">
            {messages.length === 0 ? (
              <p className="p-4 text-[14px] text-muted-foreground">
                No messages captured for this group yet.
              </p>
            ) : (
              <ul className="divide-y divide-border">
                {messages.map((msg) => (
                  <li key={msg.id} className="p-4">
                    <div className="flex items-center justify-between gap-2">
                      <span className="truncate text-[14px] font-semibold text-foreground">
                        {msg.sender}
                      </span>
                      <span className="tabular-nums shrink-0 text-[12px] text-muted-foreground">
                        {formatShortTime(msg.messageTime)}
                      </span>
                    </div>
                    <p className="mt-1 max-w-[66ch] text-[15px] leading-[22px] text-foreground">
                      {msg.text}
                    </p>
                    <p className="mt-1.5 font-mono text-[12px] text-muted-foreground">
                      dedupe: {msg.dedupeHash.slice(0, 8)}
                    </p>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </CollapsibleContent>
      </Collapsible>
    </section>
  );
}
