import * as React from "react";
import * as SwitchPrimitive from "@radix-ui/react-switch";
import { cn } from "@/lib/utils";

export const Switch = React.forwardRef<
  React.ElementRef<typeof SwitchPrimitive.Root>,
  React.ComponentPropsWithoutRef<typeof SwitchPrimitive.Root>
>(({ className, ...props }, ref) => (
  <SwitchPrimitive.Root
    ref={ref}
    className={cn(
      // 48px minimum hit target via outer padding wrapper feel while track looks crisp M3-proportioned
      "group relative inline-flex h-12 w-[56px] shrink-0 items-center justify-center rounded-full focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring disabled:cursor-not-allowed disabled:opacity-50",
      className,
    )}
    {...props}
  >
    <span
      aria-hidden="true"
      className="flex h-[30px] w-[52px] items-center rounded-full border-2 border-border-strong bg-subtle px-[2px] transition-colors duration-150 group-data-[state=checked]:border-primary group-data-[state=checked]:bg-primary"
    >
      <SwitchPrimitive.Thumb
        className={cn(
          "pointer-events-none block h-[22px] w-[22px] rounded-full bg-muted-foreground transition-transform duration-150 ease-out data-[state=checked]:translate-x-[22px] data-[state=checked]:bg-primary-foreground",
        )}
      />
    </span>
  </SwitchPrimitive.Root>
));
Switch.displayName = SwitchPrimitive.Root.displayName;
