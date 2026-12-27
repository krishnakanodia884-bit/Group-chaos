import { Easing, Interactive, interpolate, useCurrentFrame } from "remotion";
import { PhoneFrame } from "../PhoneFrame";
import { bodyFont, displayFont, monoFont } from "../fonts";

const ContextDeadlinesSceneInner = ({
  headline,
  subtitle,
}: {
  readonly headline: string;
  readonly subtitle: string;
}) => {
  const frame = useCurrentFrame();

  const reviewY = interpolate(frame, [6, 24], [24, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const deadlineY = interpolate(frame, [20, 38], [24, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const vaultOpacity = interpolate(frame, [34, 52], [0, 1], {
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
      <Interactive.Div
        name="Scene 3 Copy"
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
            backgroundColor: "#FDECEC",
            color: "#991B1B",
          }}
        >
          Context Review • Deadlines • Vault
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

      <PhoneFrame activeTab="Deadlines">
        {/* Urgent deadline card */}
        <div
          style={{
            translate: `0px ${deadlineY}px`,
            backgroundColor: "#FFFFFF",
            border: "1px solid #D5DCE6",
            borderRadius: 16,
            overflow: "hidden",
            display: "flex",
          }}
        >
          <div style={{ width: 5, backgroundColor: "#B91C1C" }} />
          <div style={{ flex: 1, padding: 14, display: "flex", flexDirection: "column", gap: 6 }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
              <span
                style={{
                  fontSize: 12,
                  fontWeight: 700,
                  padding: "3px 9px",
                  borderRadius: 999,
                  backgroundColor: "#FDECEC",
                  color: "#991B1B",
                }}
              >
                Due today
              </span>
              <span style={{ fontFamily: monoFont, fontSize: 13, fontWeight: 700, color: "#B91C1C" }}>
                11:59 PM
              </span>
            </div>
            <div style={{ fontFamily: displayFont, fontWeight: 700, fontSize: 19, color: "#131B26" }}>
              DBMS Assignment 3 PDF
            </div>
            <div style={{ fontSize: 13, color: "#4A5668" }}>
              LMS upload · Extracted from Priya N. (DBMS Lab)
            </div>
          </div>
        </div>

        {/* Review conflict protection card */}
        <div
          style={{
            translate: `0px ${reviewY}px`,
            backgroundColor: "#FFFFFF",
            border: "1px solid rgba(29, 78, 216, 0.45)",
            borderRadius: 16,
            overflow: "hidden",
            display: "flex",
          }}
        >
          <div style={{ width: 5, backgroundColor: "#1D4ED8" }} />
          <div style={{ flex: 1, padding: 14, display: "flex", flexDirection: "column", gap: 7 }}>
            <div style={{ display: "flex", gap: 8, alignItems: "center" }}>
              <span
                style={{
                  fontSize: 12,
                  fontWeight: 700,
                  padding: "3px 9px",
                  borderRadius: 999,
                  backgroundColor: "#E8F0FE",
                  color: "#143D8C",
                }}
              >
                Needs review
              </span>
              <span style={{ fontSize: 12, fontWeight: 600, color: "#4A5668" }}>
                Confirmed card protected
              </span>
            </div>
            <div style={{ fontFamily: displayFont, fontWeight: 700, fontSize: 18, color: "#131B26" }}>
              OS Quiz Venue Follow-up
            </div>
            <div style={{ fontSize: 13, color: "#131B26" }}>
              &quot;room 108 ya 112 mein hai, confirm nahi&quot;
            </div>
            <div style={{ display: "flex", gap: 8, paddingTop: 4 }}>
              <span
                style={{
                  fontSize: 12,
                  fontWeight: 700,
                  padding: "5px 10px",
                  borderRadius: 8,
                  backgroundColor: "#E8F0FE",
                  color: "#143D8C",
                }}
              >
                Compare &amp; merge
              </span>
              <span
                style={{
                  fontSize: 12,
                  fontWeight: 600,
                  padding: "5px 10px",
                  borderRadius: 8,
                  backgroundColor: "#EBF0F5",
                  color: "#4A5668",
                }}
              >
                Keep confirmed
              </span>
            </div>
          </div>
        </div>

        {/* Vault links & PDFs */}
        <div
          style={{
            opacity: vaultOpacity,
            backgroundColor: "#FFFFFF",
            border: "1px solid #D5DCE6",
            borderRadius: 16,
            padding: 14,
            display: "flex",
            flexDirection: "column",
            gap: 8,
          }}
        >
          <div style={{ fontFamily: displayFont, fontWeight: 700, fontSize: 15, color: "#131B26" }}>
            Saved to Vault
          </div>
          <div
            style={{
              backgroundColor: "#EBF0F5",
              borderRadius: 10,
              padding: "8px 10px",
              fontFamily: monoFont,
              fontSize: 12,
              color: "#1849A9",
            }}
          >
            portal.example.edu/dbms/lab-manual-v4.pdf
          </div>
          <div
            style={{
              backgroundColor: "#EBF0F5",
              borderRadius: 10,
              padding: "8px 10px",
              fontFamily: monoFont,
              fontSize: 12,
              color: "#1849A9",
            }}
          >
            forms.example.edu/sem6-electives
          </div>
        </div>
      </PhoneFrame>
    </div>
  );
};

export const ContextDeadlinesScene = Interactive.create({
  Component: ContextDeadlinesSceneInner,
  layout: "absolute-fill",
  schema: {
    headline: {
      type: "string",
      default: "Confirmed cards stay safe.",
      description: "Headline",
    },
    subtitle: {
      type: "string",
      default:
        "Uncertain Hinglish rumors go to Review instead of overwriting. Deadlines and links stay sorted by urgency.",
      description: "Subtitle",
    },
  },
});
