import type React from "react";
import { bodyFont, displayFont, monoFont } from "./fonts";

type TabId = "Today" | "Deadlines" | "Vault" | "Groups" | "Access";

export const PhoneFrame: React.FC<{
  readonly activeTab: TabId;
  readonly pillLabel?: string;
  readonly pillBg?: string;
  readonly pillColor?: string;
  readonly scale?: number;
  readonly children: React.ReactNode;
}> = ({
  activeTab,
  pillLabel = "Local-first",
  pillBg = "#E7F6EC",
  pillColor = "#14532D",
  scale = 1,
  children,
}) => {
  const tabs: readonly TabId[] = ["Today", "Deadlines", "Vault", "Groups", "Access"];

  return (
    <div
      style={{
        width: 460,
        height: 860,
        borderRadius: 46,
        backgroundColor: "#131B26",
        padding: 12,
        boxShadow: "0 30px 70px rgba(13, 19, 27, 0.24)",
        border: "2px solid #263242",
        display: "flex",
        flexDirection: "column",
        scale: `${scale}`,
        transformOrigin: "center center",
        fontFamily: bodyFont,
      }}
    >
      <div
        style={{
          flex: 1,
          borderRadius: 36,
          backgroundColor: "#F4F6F9",
          overflow: "hidden",
          display: "flex",
          flexDirection: "column",
        }}
      >
        {/* Top bar */}
        <div
          style={{
            height: 68,
            backgroundColor: "#FFFFFF",
            borderBottom: "1px solid #D5DCE6",
            padding: "0 20px",
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
          }}
        >
          <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
            <div
              style={{
                width: 30,
                height: 30,
                borderRadius: 9,
                backgroundColor: "#1D4ED8",
                color: "#FFFFFF",
                fontFamily: displayFont,
                fontWeight: 700,
                fontSize: 16,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
              }}
            >
              G
            </div>
            <span
              style={{
                fontFamily: displayFont,
                fontWeight: 700,
                fontSize: 21,
                color: "#131B26",
                letterSpacing: "-0.02em",
              }}
            >
              Group Chaos
            </span>
          </div>
          <span
            style={{
              fontFamily: monoFont,
              fontSize: 13,
              fontWeight: 500,
              padding: "5px 11px",
              borderRadius: 999,
              backgroundColor: pillBg,
              color: pillColor,
            }}
          >
            {pillLabel}
          </span>
        </div>

        {/* Screen body */}
        <div
          style={{
            flex: 1,
            padding: 18,
            display: "flex",
            flexDirection: "column",
            gap: 12,
            overflow: "hidden",
          }}
        >
          {children}
        </div>

        {/* Bottom navigation */}
        <div
          style={{
            height: 68,
            backgroundColor: "#FFFFFF",
            borderTop: "1px solid #D5DCE6",
            display: "flex",
            alignItems: "center",
            justifyContent: "space-around",
            padding: "0 8px",
          }}
        >
          {tabs.map((tab) => {
            const isActive = tab === activeTab;
            return (
              <div
                key={tab}
                style={{
                  display: "flex",
                  flexDirection: "column",
                  alignItems: "center",
                  gap: 4,
                  padding: "6px 12px",
                  borderRadius: 14,
                  backgroundColor: isActive ? "#E8F0FE" : "transparent",
                }}
              >
                <div
                  style={{
                    width: 8,
                    height: 8,
                    borderRadius: 999,
                    backgroundColor: isActive ? "#1D4ED8" : "#9AA8BA",
                  }}
                />
                <span
                  style={{
                    fontSize: 12,
                    fontWeight: isActive ? 700 : 600,
                    color: isActive ? "#143D8C" : "#4A5668",
                  }}
                >
                  {tab}
                </span>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};
