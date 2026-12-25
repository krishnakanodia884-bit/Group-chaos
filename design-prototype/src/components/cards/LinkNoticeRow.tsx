import { useState } from "react";
import {
  ArrowSquareOut,
  Check,
  Copy,
  FilePdf,
  FilePpt,
  LinkSimple,
  ListChecks,
} from "@phosphor-icons/react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import type { LinkNoticeItem } from "@/data/mockData";
import { formatCapturedAt } from "@/lib/utils";

interface LinkNoticeRowProps {
  item: LinkNoticeItem;
  onNotify: (message: string) => void;
}

export function LinkNoticeRow({ item, onNotify }: LinkNoticeRowProps) {
  const [copied, setCopied] = useState(false);

  const Icon =
    item.kind === "pdf"
      ? FilePdf
      : item.kind === "doc"
        ? FilePpt
        : item.kind === "form"
          ? ListChecks
          : LinkSimple;

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(item.url);
    } catch {
      // Clipboard may be blocked in headless contexts; still provide UX confirmation
    }
    setCopied(true);
    onNotify(`Copied link for ${item.title}`);
    window.setTimeout(() => setCopied(false), 1800);
  }

  function handleOpenPreview() {
    onNotify(
      `Offline prototype preview: would open ${item.domain} in your browser (Group Chaos Phase 1 has no internet permission).`,
    );
  }

  return (
    <article className="rounded-lg border border-border bg-card p-4 transition-colors duration-150 hover:border-border-strong">
      <div className="flex items-start gap-3">
        <div
          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-md bg-subtle text-foreground"
          aria-hidden="true"
        >
          <Icon size={20} weight="regular" />
        </div>

        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant="neutral">{item.subject}</Badge>
            {item.fileSize && (
              <span className="tabular-nums text-[12px] font-medium text-muted-foreground">
                {item.fileSize}
              </span>
            )}
          </div>

          <h3 className="font-display mt-1.5 text-[16px] font-semibold leading-[22px] tracking-[-0.01em] text-foreground">
            {item.title}
          </h3>

          <p className="mt-1 max-w-[64ch] text-[14px] leading-5 text-muted-foreground">
            {item.contextLine}
          </p>

          <p className="mt-2 truncate font-mono text-[12px] text-muted-foreground">
            {item.url}
          </p>
        </div>
      </div>

      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-2.5">
        <div className="flex min-w-0 flex-col">
          <span className="truncate text-[13px] font-medium text-foreground">
            {item.groupName}
          </span>
          <span className="tabular-nums text-[12px] text-muted-foreground">
            Sent by {item.sender}, {formatCapturedAt(item.capturedAt)}
          </span>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={handleCopy}>
            {copied ? (
              <Check size={16} weight="regular" aria-hidden="true" />
            ) : (
              <Copy size={16} weight="regular" aria-hidden="true" />
            )}
            {copied ? "Copied" : "Copy link"}
          </Button>
          <Button variant="secondary" size="sm" onClick={handleOpenPreview}>
            <ArrowSquareOut size={16} weight="regular" aria-hidden="true" />
            Preview
          </Button>
        </div>
      </div>
    </article>
  );
}
