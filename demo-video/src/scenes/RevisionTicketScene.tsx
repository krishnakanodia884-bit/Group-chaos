import { Easing, Interactive, interpolate, useCurrentFrame, useVideoConfig } from "remotion";
import { PhoneFrame } from "../PhoneFrame";
import { bodyFont, displayFont, monoFont } from "../fonts";

const DiffStripRow: React.FC<{
  readonly label: string;
  readonly oldValue: string;
  readonly newValue: string;
  readonly delay: number;
}> = ({ label, oldValue, newValue, delay }) => {
  const frame = useCurrentFrame();
  const opacity = interpolate(frame, [delay, delay + 14], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const slideX = interpolate(frame, [delay, delay + 16], [16, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });

  return (
    <div
      style={{
        opacity,
        translate: `${slideX}px 0px`,
        backgroundColor: "#FEF3E2",
        border: "1px solid rgba(184, 86, 10, 0.35)",
        borderRadius: 10,
        padding: "8px 12px",
        display: "flex",
        alignItems: "center",
        gap: 10,
        fontSize: 15,
      }}
    >
      <span style={{ fontWeight: 600, color: "#8A3F06", minWidth: 50 }}>{label}:</span>
      <span
        style={{
          color: "#4A5668",
          textDecoration: "line-through",
          fontFamily: monoFont,
          fontSize: 14,
        }}
      >
        {oldValue}
      </span>
      <span style={{ color: "#B8560A", fontWeight: 700 }}>→</span>
      <span
        style={{
          color: "#131B26",
          fontWeight: 700,
          fontFamily: monoFont,
          fontSize: 15,
        }}
      >
        {newValue}
      </span>
    </div>
  );
};

const RevisionTicketSceneInner = ({
  headline,
  subtitle,
}: {
  readonly headline: string;
  readonly subtitle: string;
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const confirmStart = Math.round(2.7 * fps);
  const confirmDone = confirmStart + 16;
  const isConfirmed = frame >= confirmDone;

  const tapRingOpacity = interpolate(
    frame,
    [confirmStart - 6, confirmStart, confirmStart + 14],
    [0, 1, 0],
    {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
    }
  );
  const tapRingScale = interpolate(frame, [confirmStart - 6, confirmStart + 14], [0.6, 1.4], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const cardScale = interpolate(frame, [8, 26], [0.95, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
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
      <Interactive.Div
        name="Scene 2 Copy"
        style={{
          flex: 1,
          display: "flex",
          flexDirection: "column",
          gap: 28,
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
            backgroundColor: "#FEF3E2",
            color: "#8A3F06",
          }}
        >
          Today • Revision Ticket Diff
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
      </Interactive.Div>

      <PhoneFrame activeTab="Today">
        {/* Sub-tabs */}
        <div style={{ display: "flex", gap: 8 }}>
          <div
            style={{
              padding: "6px 14px",
              borderRadius: 999,
              backgroundColor: "#1D4ED8",
              color: "#FFFFFF",
              fontSize: 13,
              fontWeight: 700,
            }}
          >
            Updates (2)
          </div>
          <div
            style={{
              padding: "6px 14px",
              borderRadius: 999,
              backgroundColor: "#EBF0F5",
              color: "#4A5668",
              fontSize: 13,
              fontWeight: 600,
            }}
          >
            Review (1)
          </div>
          <div
            style={{
              padding: "6px 14px",
              borderRadius: 999,
              backgroundColor: "#EBF0F5",
              color: "#4A5668",
              fontSize: 13,
              fontWeight: 600,
            }}
          >
            Raw chat
          </div>
        </div>

        {/* Hero Revision Ticket card */}
        <div
          style={{
            scale: `${cardScale}`,
            backgroundColor: "#FFFFFF",
            border: "1px solid #D5DCE6",
            borderRadius: 18,
            overflow: "hidden",
            display: "flex",
          }}
        >
          <div
            style={{
              width: 5,
              backgroundColor: isConfirmed ? "#166534" : "#B8560A",
            }}
          />
          <div
            style={{
              flex: 1,
              padding: 16,
              display: "flex",
              flexDirection: "column",
              gap: 10,
            }}
          >
            <div style={{ display: "flex", gap: 8, alignItems: "center" }}>
              <span
                style={{
                  padding: "3px 10px",
                  borderRadius: 999,
                  fontSize: 12,
                  fontWeight: 700,
                  backgroundColor: isConfirmed ? "#E7F6EC" : "#FEF3E2",
                  color: isConfirmed ? "#14532D" : "#8A3F06",
                }}
              >
                {isConfirmed ? "Confirmed" : "Shifted"}
              </span>
              <span
                style={{
                  padding: "3px 10px",
                  borderRadius: 999,
                  fontSize: 12,
                  fontWeight: 600,
                  backgroundColor: "#EBF0F5",
                  color: "#4A5668",
                }}
              >
                DBMS
              </span>
            </div>

            <div
              style={{
                fontFamily: displayFont,
                fontWeight: 700,
                fontSize: 22,
                color: "#131B26",
              }}
            >
              DBMS Lab Session
            </div>

            <div style={{ display: "flex", gap: 12, alignItems: "center", fontSize: 15 }}>
              <span style={{ fontWeight: 700, color: "#131B26" }}>Tomorrow</span>
              <span style={{ fontWeight: 700, color: "#1849A9", fontFamily: monoFont }}>
                11:15 AM
              </span>
              <span
                style={{
                  padding: "2px 9px",
                  borderRadius: 8,
                  backgroundColor: "#EBF0F5",
                  fontWeight: 600,
                  color: "#131B26",
                }}
              >
                CS-304
              </span>
            </div>

            <DiffStripRow label="Time" oldValue="10:00 AM" newValue="11:15 AM" delay={18} />
            <DiffStripRow label="Venue" oldValue="LT-2" newValue="CS-304" delay={30} />

            <div style={{ fontSize: 12, color: "#4A5668" }}>
              Source: Aarav (CR) · &quot;Kal 10 baje DBMS lab 11:15 pe shift...&quot;
            </div>

            <div
              style={{
                borderTop: "1px solid #D5DCE6",
                paddingTop: 10,
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
              }}
            >
              <div style={{ position: "relative", display: "flex", alignItems: "center", gap: 10 }}>
                {!isConfirmed ? (
                  <div
                    style={{
                      padding: "6px 14px",
                      borderRadius: 10,
                      backgroundColor: "#E7F6EC",
                      color: "#166534",
                      fontSize: 14,
                      fontWeight: 700,
                    }}
                  >
                    Confirm
                  </div>
                ) : (
                  <div
                    style={{
                      padding: "6px 14px",
                      borderRadius: 10,
                      backgroundColor: "#E7F6EC",
                      color: "#14532D",
                      fontSize: 13,
                      fontWeight: 700,
                    }}
                  >
                    Protected against overwrite
                  </div>
                )}

                <div
                  style={{
                    position: "absolute",
                    left: 34,
                    width: 34,
                    height: 34,
                    borderRadius: 999,
                    border: "3px solid #166534",
                    opacity: tapRingOpacity,
                    scale: `${tapRingScale}`,
                  }}
                />
              </div>

              <div
                style={{
                  padding: "6px 14px",
                  borderRadius: 10,
                  backgroundColor: isConfirmed ? "#1D4ED8" : "#EBF0F5",
                  color: isConfirmed ? "#FFFFFF" : "#7B8798",
                  fontSize: 14,
                  fontWeight: 700,
                }}
              >
                Add to calendar
              </div>
            </div>
          </div>
        </div>

        {/* Secondary calm card */}
        <div
          style={{
            backgroundColor: "#FFFFFF",
            border: "1px solid #D5DCE6",
            borderRadius: 16,
            padding: 14,
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
          }}
        >
          <div>
            <div style={{ fontWeight: 700, fontSize: 16, color: "#131B26" }}>
              Applied Math III Cancelled
            </div>
            <div style={{ fontSize: 13, color: "#4A5668" }}>Today 2:00 PM · Makeup next week</div>
          </div>
          <span
            style={{
              padding: "4px 10px",
              borderRadius: 999,
              backgroundColor: "#FDECEC",
              color: "#991B1B",
              fontSize: 12,
              fontWeight: 700,
            }}
          >
            Cancelled
          </span>
        </div>
      </PhoneFrame>
    </div>
  );
};

export const RevisionTicketScene = Interactive.create({
  Component: RevisionTicketSceneInner,
  layout: "absolute-fill",
  schema: {
    headline: {
      type: "string",
      default: "Spot every shift in 2 seconds.",
      description: "Headline",
    },
    subtitle: {
      type: "string",
      default:
        "Old vs. new time and room diffs sit behind clear rails. Tap Confirm to lock it and export straight to calendar.",
      description: "Subtitle",
    },
  },
});
