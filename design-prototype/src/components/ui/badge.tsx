import * as React from "react";
import { cva, type VariantProps } from "class-variance-authority";
import { cn } from "@/lib/utils";

const badgeVariants = cva(
  "inline-flex items-center gap-1 whitespace-nowrap rounded-sm px-2 py-0.5 text-[12px] font-medium leading-[16px] shrink-0",
  {
    variants: {
      variant: {
        neutral: "bg-subtle text-muted-foreground border border-border",
        primary: "bg-primary-soft text-primary-soft-foreground border border-transparent",
        shift: "bg-shift-soft text-shift-foreground border border-transparent",
        urgent: "bg-urgent-soft text-urgent-foreground border border-transparent",
        ok: "bg-ok-soft text-ok-foreground border border-transparent",
        future: "bg-future-soft text-future-foreground border border-border",
      },
    },
    defaultVariants: {
      variant: "neutral",
    },
  },
);

export interface BadgeProps
  extends React.HTMLAttributes<HTMLSpanElement>,
    VariantProps<typeof badgeVariants> {}

export function Badge({ className, variant, ...props }: BadgeProps) {
  return <span className={cn(badgeVariants({ variant }), className)} {...props} />;
}
