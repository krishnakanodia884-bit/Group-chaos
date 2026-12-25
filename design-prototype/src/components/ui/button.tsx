import * as React from "react";
import { Slot } from "@radix-ui/react-slot";
import { cva, type VariantProps } from "class-variance-authority";
import { cn } from "@/lib/utils";

const buttonVariants = cva(
  "gc-press inline-flex items-center justify-center gap-2 whitespace-nowrap rounded-md text-[14px] font-medium leading-none select-none disabled:pointer-events-none disabled:opacity-50 [&_svg]:shrink-0",
  {
    variants: {
      variant: {
        default:
          "bg-primary text-primary-foreground hover:opacity-92 border border-transparent",
        secondary:
          "bg-primary-soft text-primary-soft-foreground border border-border hover:border-border-strong",
        outline:
          "bg-card text-foreground border border-border-strong hover:bg-subtle",
        ghost:
          "bg-transparent text-foreground border border-transparent hover:bg-subtle",
        link:
          "bg-transparent text-primary-text hover:underline underline-offset-4 border border-transparent px-1",
        destructive:
          "bg-destructive text-destructive-foreground border border-transparent hover:opacity-92",
        "destructive-outline":
          "bg-card text-urgent-foreground border border-destructive hover:bg-urgent-soft",
      },
      size: {
        default: "min-h-12 px-4 py-2.5",
        sm: "min-h-12 px-3 py-2 text-[13px]",
        icon: "h-12 w-12 p-0",
      },
    },
    defaultVariants: {
      variant: "default",
      size: "default",
    },
  },
);

export interface ButtonProps
  extends React.ButtonHTMLAttributes<HTMLButtonElement>,
    VariantProps<typeof buttonVariants> {
  asChild?: boolean;
}

export const Button = React.forwardRef<HTMLButtonElement, ButtonProps>(
  ({ className, variant, size, asChild = false, type = "button", ...props }, ref) => {
    const Comp = asChild ? Slot : "button";
    return (
      <Comp
        type={asChild ? undefined : type}
        className={cn(buttonVariants({ variant, size, className }))}
        ref={ref}
        {...props}
      />
    );
  },
);
Button.displayName = "Button";

export { buttonVariants };
