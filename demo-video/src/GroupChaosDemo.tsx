import { linearTiming, TransitionSeries } from "@remotion/transitions";
import { fade } from "@remotion/transitions/fade";
import { slide } from "@remotion/transitions/slide";
import { ChaosScene } from "./scenes/ChaosScene";
import { ContextDeadlinesScene } from "./scenes/ContextDeadlinesScene";
import { PrivacyOutroScene } from "./scenes/PrivacyOutroScene";
import { RevisionTicketScene } from "./scenes/RevisionTicketScene";

export const GroupChaosDemo = () => {
  return (
    <TransitionSeries>
      <TransitionSeries.Sequence name="Scene 1 - Noise Filter" durationInFrames={155}>
        <ChaosScene
          name="Chaos Scene"
          headline="200 noisy messages. Only 2 that matter."
          subtitle="Hinglish greetings, stickers, and join alerts are filtered offline while real class shifts surface immediately."
          style={{ backgroundColor: "#F4F6F9" }}
        />
      </TransitionSeries.Sequence>

      <TransitionSeries.Transition
        presentation={slide({ direction: "from-right" })}
        timing={linearTiming({ durationInFrames: 15 })}
      />

      <TransitionSeries.Sequence name="Scene 2 - Revision Ticket" durationInFrames={170}>
        <RevisionTicketScene
          name="Revision Ticket Scene"
          headline="Spot every shift in 2 seconds."
          subtitle="Old vs. new time and room diffs sit behind clear rails. Tap Confirm to lock it and export straight to calendar."
          style={{ backgroundColor: "#F4F6F9" }}
        />
      </TransitionSeries.Sequence>

      <TransitionSeries.Transition
        presentation={slide({ direction: "from-right" })}
        timing={linearTiming({ durationInFrames: 15 })}
      />

      <TransitionSeries.Sequence name="Scene 3 - Review & Deadlines" durationInFrames={165}>
        <ContextDeadlinesScene
          name="Context Deadlines Scene"
          headline="Confirmed cards stay safe."
          subtitle="Uncertain Hinglish rumors go to Review instead of overwriting. Deadlines and links stay sorted by urgency."
          style={{ backgroundColor: "#F4F6F9" }}
        />
      </TransitionSeries.Sequence>

      <TransitionSeries.Transition
        presentation={fade()}
        timing={linearTiming({ durationInFrames: 15 })}
      />

      <TransitionSeries.Sequence name="Scene 4 - Local-First Privacy" durationInFrames={155}>
        <PrivacyOutroScene
          name="Privacy Outro Scene"
          brandTitle="Group Chaos"
          tagline="Important updates, easier to find — right on your phone."
          style={{ backgroundColor: "#F4F6F9" }}
        />
      </TransitionSeries.Sequence>
    </TransitionSeries>
  );
};
