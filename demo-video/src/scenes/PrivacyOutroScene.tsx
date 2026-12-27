import { Easing, Interactive, interpolate, useCurrentFrame } from "remotion";
import { bodyFont, displayFont, monoFont } from "../fonts";

const PILLARS: readonly { readonly title: string; readonly detail: string; readonly delay: number }[] = [
  {
    title: "Groups off by default",
    detail: "Unwatched chats are never saved",
    delay: 12,
  },
  {
    title: "72-hour auto-delete",
    detail: "Raw message text & extra context expire automatically",
    delay: 22,
  },
  {
    title: "Private local backup",
    detail: "Export & restore cards, vault, and settings anytime",
    delay: 32,
  },
  {
    title: "Zero cloud sync or ads",
    detail: "Works offline on your Android phone",
    delay: 42,
  },
];

const PrivacyCardItem: React.FC<{
  readonly title: string;
  readonly detail: string;
  readonly delay: number;
}> = ({ title, detail, delay }) => {
  const frame = useCurrentFrame();
  const opacity = interpolate(frame, [delay, delay + 14], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const y = interpolate(frame, [delay, delay + 16], [20, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });

  return (
    <div
      style={{
        opacity,
        translate: `0px ${y}px`,
        backgroundColor: "#FFFFFF",
        border: "1px solid #D5DCE6",
        borderRadius: 20,
        padding: "28px 32px",
        display: "flex",
        flexDirection: "column",
        gap: 8,
        borderLeft: "6px solid #166534",
      }}
    >
      <div
        style={{
          fontFamily: displayFont,
          fontSize: 34,
          fontWeight: 700,
          color: "#131B26",
        }}
      >
        {title}
      </div>
      <div
        style={{
          fontFamily: bodyFont,
          fontSize: 28,
          color: "#4A5668",
        }}
      >
        {detail}
      </div>
    </div>
  );
};

const PrivacyOutroSceneInner = ({
  brandTitle,
  tagline,
}: {
  readonly brandTitle: string;
  readonly tagline: string;
}) => {
  const frame = useCurrentFrame();

  return (
    <div
      style={{
        flex: 1,
        width: "100%",
        height: "100%",
        backgroundColor: "#F4F6F9",
        padding: "100px 110px",
        boxSizing: "border-box",
        display: "flex",
        flexDirection: "column",
        justifyContent: "space-between",
      }}
    >
      <Interactive.Div
        name="Scene 4 Brand Hero"
        style={{
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
          textAlign: "center",
          gap: 18,
          opacity: interpolate(frame, [0, 16], [0, 1], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
          }),
          scale: interpolate(frame, [0, 22], [0.95, 1], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            easing: Easing.bezier(0.16, 1, 0.3, 1),
            output: "perceptual-scale",
          }),
        }}
      >
        <div
          style={{
            fontFamily: monoFont,
            fontSize: 22,
            fontWeight: 500,
            padding: "8px 20px",
            borderRadius: 999,
            backgroundColor: "#E7F6EC",
            color: "#14532D",
          }}
        >
          Local-first WhatsApp Group Summarizer for Android
        </div>
        <h1
          style={{
            margin: 0,
            fontFamily: displayFont,
            fontSize: 96,
            letterSpacing: "-0.045em",
            lineHeight: 1.02,
            color: "#131B26",
          }}
        >
          {brandTitle}
        </h1>
        <p
          style={{
            margin: 0,
            fontFamily: bodyFont,
            fontSize: 44,
            color: "#4A5668",
          }}
        >
          {tagline}
        </p>
      </Interactive.Div>

      <div
        style={{
          display: "grid",
          gridTemplateColumns: "1fr 1fr",
          gap: 24,
        }}
      >
        {PILLARS.map((pillar) => (
          <PrivacyCardItem
            key={pillar.title}
            title={pillar.title}
            detail={pillar.detail}
            delay={pillar.delay}
          />
        ))}
      </div>
    </div>
  );
};

export const PrivacyOutroScene = Interactive.create({
  Component: PrivacyOutroSceneInner,
  layout: "absolute-fill",
  schema: {
    brandTitle: {
      type: "string",
      default: "Group Chaos",
      description: "Brand title",
    },
    tagline: {
      type: "string",
      default: "Important updates, easier to find — right on your phone.",
      description: "Tagline",
    },
  },
});
