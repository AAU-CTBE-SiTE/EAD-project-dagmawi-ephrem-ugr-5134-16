import { RequireAuth } from "@/components/auth/require-auth";
import { RoutePlaceholder } from "@/components/shell/route-placeholder";

export default function DiscoverPage() {
  return (
    <RequireAuth>
      <RoutePlaceholder
        taskId="JAM-31"
        title="Explore musicians & sessions"
        description="URL-synced filters, role/genre/skill tags, and live paginated results connect to identity-service and collaboration-service in JAM-31."
      />
    </RequireAuth>
  );
}
