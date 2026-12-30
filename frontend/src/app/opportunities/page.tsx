import { RequireAuth } from "@/components/auth/require-auth";
import { RoutePlaceholder } from "@/components/shell/route-placeholder";

export default function OpportunitiesPage() {
  return (
    <RequireAuth>
      <RoutePlaceholder
        taskId="JAM-32"
        title="Open calls & applicants"
        description="Post collaboration calls, review pending musicians, and track live remaining positions backed by pessimistic locking in JAM-32."
      />
    </RequireAuth>
  );
}
