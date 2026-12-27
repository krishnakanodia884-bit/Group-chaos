import { Composition, Folder } from "remotion";
import { GroupChaosDemo } from "./GroupChaosDemo";
import { ChaosScene } from "./scenes/ChaosScene";
import { ContextDeadlinesScene } from "./scenes/ContextDeadlinesScene";
import { PrivacyOutroScene } from "./scenes/PrivacyOutroScene";
import { RevisionTicketScene } from "./scenes/RevisionTicketScene";

export const RemotionRoot = () => {
  return (
    <>
      <Composition
        id="GroupChaosDemo"
        component={GroupChaosDemo}
        durationInFrames={600}
        fps={30}
        width={1920}
        height={1080}
      />
      <Folder name="Scenes">
        <Composition
          id="ChaosScene"
          component={ChaosScene}
          durationInFrames={155}
          fps={30}
          width={1920}
          height={1080}
          defaultProps={{
            headline: "200 noisy messages. Only 2 that matter.",
            subtitle:
              "Hinglish greetings, stickers, and join alerts are filtered offline while real class shifts surface immediately.",
            style: { backgroundColor: "#F4F6F9" },
          }}
        />
        <Composition
          id="RevisionTicketScene"
          component={RevisionTicketScene}
          durationInFrames={170}
          fps={30}
          width={1920}
          height={1080}
          defaultProps={{
            headline: "Spot every shift in 2 seconds.",
            subtitle:
              "Old vs. new time and room diffs sit behind clear rails. Tap Confirm to lock it and export straight to calendar.",
            style: { backgroundColor: "#F4F6F9" },
          }}
        />
        <Composition
          id="ContextDeadlinesScene"
          component={ContextDeadlinesScene}
          durationInFrames={165}
          fps={30}
          width={1920}
          height={1080}
          defaultProps={{
            headline: "Confirmed cards stay safe.",
            subtitle:
              "Uncertain Hinglish rumors go to Review instead of overwriting. Deadlines and links stay sorted by urgency.",
            style: { backgroundColor: "#F4F6F9" },
          }}
        />
        <Composition
          id="PrivacyOutroScene"
          component={PrivacyOutroScene}
          durationInFrames={155}
          fps={30}
          width={1920}
          height={1080}
          defaultProps={{
            brandTitle: "Group Chaos",
            tagline: "Important updates, easier to find — right on your phone.",
            style: { backgroundColor: "#F4F6F9" },
          }}
        />
      </Folder>
    </>
  );
};
