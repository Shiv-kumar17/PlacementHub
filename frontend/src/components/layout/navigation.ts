import {
  BarChart3,
  Bell,
  Building2,
  FileText,
  GitCompare,
  Inbox,
  KanbanSquare,
  LayoutDashboard,
  MapPin,
  Settings,
  Sparkles,
  UserRound,
  Users,
  type LucideIcon,
} from "lucide-react";

export interface NavItem {
  label: string;
  to: string;
  icon: LucideIcon;
  /** Planned but not built yet: shown disabled with a "Soon" badge, never as a working page. */
  comingInPhase?: number;
}

export interface NavGroup {
  label: string;
  items: NavItem[];
}

// Mirrors docs/ARCHITECTURE.md §7 (page map). Unbuilt pages are honest placeholders.
export const navigation: NavGroup[] = [
  {
    label: "Discover",
    items: [
      { label: "Dashboard", to: "/app", icon: LayoutDashboard },
      { label: "Opportunities", to: "/app/opportunities", icon: Inbox, comingInPhase: 2 },
      { label: "Companies", to: "/app/companies", icon: Building2, comingInPhase: 3 },
    ],
  },
  {
    label: "Decide",
    items: [
      { label: "Recommendations", to: "/app/recommendations", icon: Sparkles, comingInPhase: 4 },
      { label: "Compare", to: "/app/compare", icon: GitCompare, comingInPhase: 4 },
      { label: "Location & salary", to: "/app/location", icon: MapPin, comingInPhase: 3 },
      { label: "Resume & skills", to: "/app/resume", icon: FileText, comingInPhase: 4 },
    ],
  },
  {
    label: "Track",
    items: [
      { label: "Applications", to: "/app/applications", icon: KanbanSquare, comingInPhase: 5 },
      { label: "Notifications", to: "/app/notifications", icon: Bell, comingInPhase: 5 },
      { label: "Analytics", to: "/app/analytics", icon: BarChart3, comingInPhase: 5 },
    ],
  },
  {
    label: "Community",
    items: [{ label: "Alumni", to: "/app/alumni", icon: Users, comingInPhase: 5 }],
  },
  {
    label: "Account",
    items: [
      { label: "Profile", to: "/app/profile", icon: UserRound },
      { label: "Settings", to: "/app/settings", icon: Settings },
    ],
  },
];
