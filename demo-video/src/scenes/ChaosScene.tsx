import { Easing, Interactive, interpolate, useCurrentFrame, useVideoConfig } from "remotion";
import { PhoneFrame } from "../PhoneFrame";
import { bodyFont, displayFont, monoFont } from "../fonts";

type BubbleSpec = {
  readonly id: string;
  readonly sender: string;
  readonly text: string;
  readonly isNoise: boolean;
  readonly tag?: string;
  readonly delayFrames: number;
};

const BUBBLES: readonly BubbleSpec[] = [
  {
    id: "b1",
    sender: "Rahul",
    text: "gm sir",
    isNoise: true,
    tag: "Greeting filtered",
    delayFrames: 6,
  },
  {
    id: "b2",
    sender: "Aarav (CR)",
    text: "Kal 10 baje DBMS lab 11:15 pe shift — LT-2 ki jagah CS-304",
    isNoise: false,
    tag: "Shift captured",
    delayFrames: 18,
  },
  {
    id: "b3",
    sender: "Neha",
    text: "okkk 👍",
    isNoise: true,
    tag: "Ack filtered",
    delayFrames: 30,
  },
  {
    id: "b4",
    sender: "Priya N.",
    text: "Assignment 3 PDF aaj raat 11:59 tak LMS pe upload karna hai",
    isNoise: false,
    tag: "Deadline kept",
    delayFrames: 42,
  },
  {
    id: "b5",
    sender: "WhatsApp",
    text: "Sticker • Aarav joined via invite link",
    isNoise: true,
    tag: "System noise hidden",
    delayFrames: 54,
  },
];

const ChatBubbleRow: React.FC<{ readonly bubble: BubbleSpec }> = ({ bubble }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enterOpacity = interpolate(
    frame,
    [bubble.delayFrames, bubble.delayFrames + 12],
    [0, 1],
    {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: Easing.bezier(0.16, 1, 0.3, 1),
    }
  );
  const enterY = interpolate(
    frame,
    [bubble.delayFrames, bubble.delayFrames + 14],
    [22, 0],
    {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: Easing.bezier(0.16, 1, 0.3, 1),
    }
  );

  // Filter animation turns on around 2.4s into scene 1
  const filterStart = Math.round(2.4 * fps);
  const filterEnd = filterStart + 18;
  const noiseDim = bubble.isNoise
    ? interpolate(frame, [filterStart, filterEnd], [1, 0.34], {
        extrapolateLeft: "clamp",
        extrapolateRight: "clamp",
      })
    : 1;
  const pillOpacity = interpolate(frame, [filterStart + 4, filterEnd + 6], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <div
      style={{
        opacity: enterOpacity * noiseDim,
        translate: `0px ${enterY}px`,
        backgroundColor: bubble.isNoise ? "#F8FAFC" : "#FFFFFF",
        border: bubble.isNoise ? "1px solid #D5DCE6" : "2px solid #B8560A",
        borderRadius: 14,
        padding: "11px 13px",
        display: "flex",
        flexDirection: "column",
        gap: 5,
      }}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
        <span style={{ fontSize: 13, fontWeight: 700, color: "#131B26" }}>{bubble.sender}</span>
        {bubble.tag ? (
          <span
            style={{
              opacity: pillOpacity,
              fontFamily: monoFont,
              fontSize: 11,
              fontWeight: 500,
              padding: "2px 8px",
              borderRadius: 999,
              backgroundColor: bubble.isNoise ? "#EBF0F5" : "#FEF3E2",
              color: bubble.isNoise ? "#4A5668" : "#8A3F06",
            }}
          >
            {bubble.tag}
          </span>
        ) : null}
      </div>
      <div
        style={{
          fontSize: 15,
          lineHeight: 1.35,
          color: bubble.isNoise ? "#4A5668" : "#131B26",
          fontWeight: bubble.isNoise ? 400 : 600,
          textDecoration: bubble.isNoise && frame >= filterEnd ? "line-through" : "none",
        }}
      >
        {bubble.text}
      </div>
    </div>
  );
};

const ChaosSceneInner = ({
  headline,
  subtitle,
}: {
  readonly headline: string;
  readonly subtitle: string;
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const phoneScale = interpolate(frame, [4, 24], [0.94, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const filterBadgeProgress = interpolate(frame, [2.3 * fps, 3.0 * fps], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <div
      style={{
        flex: 1,
        width: "100%",
        height: "100%",
        backgroundColor: "#F4F6F9",
        padding: "100px 100px",
        boxSizing: "border-box",
        display: "flex",
        alignItems: "center",
        justifyContent: "space-between",
        gap: 80,
      }}
    >
      {/* Left editorial copy */}
      <Interactive.Div
        name="Scene 1 Copy"
        style={{
          flex: 1,
          display: "flex",
          flexDirection: "column",
          gap: 28,
          opacity: interpolate(frame, [0, 18], [0, 1], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
          }),
          translate: interpolate(frame, [0, 20], ["0px 26px", "0px 0px"], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            easing: Easing.bezier(0.16, 1, 0.3, 1),
          }),
        }}
      >
        <div
          style={{
            alignSelf: "flex-start",
            fontFamily: monoFont,
            fontSize: 22,
            fontWeight: 500,
            padding: "8px 18px",
            borderRadius: 999,
            backgroundColor: "#E8F0FE",
            color: "#143D8C",
          }}
        >
          com.whatsapp • Offline Noise Filter
        </div>
        <h1
          style={{
            margin: 0,
            fontFamily: displayFont,
            fontSize: 88,
            lineHeight: 1.04,
            letterSpacing: "-0.04em",
            color: "#131B26",
          }}
        >
          {headline}
        </h1>
        <p
          style={{
            margin: 0,
            fontFamily: bodyFont,
            fontSize: 42,
            lineHeight: 1.32,
            color: "#4A5668",
            maxWidth: 820,
          }}
        >
          {subtitle}
        </p>
        <div
          style={{
            opacity: filterBadgeProgress,
            display: "flex",
            gap: 16,
            marginTop: 8,
          }}
        >
          <div
            style={{
              backgroundColor: "#FFFFFF",
              border: "1px solid #D5DCE6",
              borderRadius: 16,
              padding: "14px 22px",
              fontFamily: bodyFont,
              fontSize: 26,
              fontWeight: 600,
              color: "#166534",
            }}
          >
            3 noise messages muted • 2 actionable updates kept
          </div>
        </div>
      </Interactive.Div>

      {/* Right phone */}
      <PhoneFrame activeTab="Today" scale={phoneScale}>
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            paddingBottom: 4,
          }}
        >
          <span style={{ fontFamily: displayFont, fontWeight: 700, fontSize: 18, color: "#131B26" }}>
            DBMS Lab Section 2
          </span>
          <span
            style={{
              fontFamily: monoFont,
              fontSize: 12,
              padding: "4px 10px",
              borderRadius: 999,
              backgroundColor: filterBadgeProgress > 0.5 ? "#E7F6EC" : "#E8F0FE",
              color: filterBadgeProgress > 0.5 ? "#14532D" : "#143D8C",
            }}
          >
            {filterBadgeProgress > 0.5 ? "Filtered locally" : "Incoming stream"}
          </span>
        </div>
        {BUBBLES.map((bubble) => (
          <ChatBubbleRow key={bubble.id} bubble={bubble} />
        ))}
      </PhoneFrame>
    </div>
  );
};

export const ChaosScene = Interactive.create({
  Component: ChaosSceneInner,
  layout: "absolute-fill",
  schema: {
    headline: {
      type: "string",
      default: "200 noisy messages. Only 2 that matter.",
      description: "Headline",
    },
    subtitle: {
      type: "string",
      default:
        "Hinglish greetings, stickers, and join alerts are filtered offline while real class shifts surface immediately.",
      description: "Subtitle",
    },
  },
});
