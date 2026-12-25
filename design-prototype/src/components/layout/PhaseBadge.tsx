import { Badge } from "@/components/ui/badge";
import { cn } from "@/lib/utils";

interface PhaseBadgeProps {
  phase: 2 | 3;
  className?: string;
}

export function PhaseBadge({ phase, className }: PhaseBadgeProps) {
  return (
    <Badge
      variant="future"
      className={cn("tabular-nums", className)}
      title={`Planned for Phase ${phase}. Not yet built in the Android app.`}
    >
      Phase {phase}
    </Badge>
  );
}
