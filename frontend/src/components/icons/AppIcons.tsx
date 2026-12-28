import type { ReactNode } from "react";

export function HomeIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="m3 10 9-7 9 7" />
          <path d="M5 9v11h14V9M9 20v-6h6v6" />
        </>
      }
    />
  );
}
export function PersonIcon() {
  return (
    <Icon
      paths={
        <>
          <circle cx="12" cy="8" r="3.5" />
          <path d="M5 20c.7-3.1 3.2-5 7-5s6.3 1.9 7 5" />
        </>
      }
    />
  );
}
export function ReviewIcon() {
  return (
    <Icon
      paths={
        <>
          <rect x="4" y="4" width="16" height="17" rx="2" />
          <path d="M8 9h8M8 13h5M8 17l1.5 1.5L12 16" />
          <path d="M9 4V2h6v2" />
        </>
      }
    />
  );
}
export function CalendarIcon() {
  return (
    <Icon
      paths={
        <>
          <rect x="3" y="5" width="18" height="16" rx="2" />
          <path d="M7 3v4M17 3v4M3 10h18M8 14h2M14 14h2M8 17h2" />
        </>
      }
    />
  );
}
export function LayersIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="m12 3 9 5-9 5-9-5 9-5Z" />
          <path d="m3 12 9 5 9-5M3 16l9 5 9-5" />
        </>
      }
    />
  );
}
export function RefreshIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="M20 7v5h-5M4 17v-5h5" />
          <path d="M5.5 9A7 7 0 0 1 18 6l2 2M4 16l2 2a7 7 0 0 0 12.5-3" />
        </>
      }
    />
  );
}
export function ArrowIcon() {
  return <Icon paths={<path d="m9 18 6-6-6-6" />} />;
}
export function ChevronUpIcon() {
  return <Icon paths={<path d="m18 15-6-6-6 6" />} />;
}
export function ChevronDownIcon() {
  return <Icon paths={<path d="m6 9 6 6 6-6" />} />;
}
export function ChartIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="M4 19V5M4 19h17" />
          <path d="m7 15 4-4 3 2 5-7" />
          <circle cx="19" cy="6" r="1" />
        </>
      }
    />
  );
}
export function CheckIcon() {
  return (
    <Icon
      paths={
        <>
          <circle cx="12" cy="12" r="9" />
          <path d="m8 12 2.5 2.5L16 9" />
        </>
      }
    />
  );
}
export function ShieldIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="M12 3 20 6v5c0 5-3.4 8.5-8 10-4.6-1.5-8-5-8-10V6l8-3Z" />
          <path d="m9 12 2 2 4-4" />
        </>
      }
    />
  );
}
export function NotificationIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="M18 9a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9" />
          <path d="M10 21h4" />
        </>
      }
    />
  );
}
export function HistoryIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="M3 12a9 9 0 1 0 2.6-6.4L3 8" />
          <path d="M3 3v5h5M12 7v5l3 2" />
        </>
      }
    />
  );
}
export function BrandIcon() {
  return (
    <Icon
      paths={
        <>
          <path d="M12 3c-4.5 0-8 3.2-8 7.5 0 2.1 1 4 2.6 5.3L6 20l4.3-2.1c.6.1 1.1.1 1.7.1 4.5 0 8-3.2 8-7.5S16.5 3 12 3Z" />
          <path d="M9 9.5h.01M12 9.5h.01M15 9.5h.01" />
        </>
      }
    />
  );
}

export function Icon({ paths }: { paths: ReactNode }) {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      {paths}
    </svg>
  );
}
