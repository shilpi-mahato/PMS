import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { EmptyMessage } from "@/components/Feedback";

export function RatingDistributionChart({
  entries,
}: {
  entries: [string, number][];
}) {
  if (entries.length === 0) {
    return <EmptyMessage>No rating distribution is available.</EmptyMessage>;
  }

  return (
    <ResponsiveContainer width="100%" height={220}>
      <BarChart data={entries.map(([rating, count]) => ({ rating, count }))}>
        <CartesianGrid strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey="rating" />
        <YAxis allowDecimals={false} />
        <Tooltip />
        <Bar dataKey="count" fill="#00a78f" radius={[5, 5, 0, 0]} />
      </BarChart>
    </ResponsiveContainer>
  );
}
