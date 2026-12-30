import { RequireAuth } from "@/components/auth/require-auth";
import { RoutePlaceholder } from "@/components/shell/route-placeholder";

export default function NotificationsPage() {
  return (
    <RequireAuth>
      <RoutePlaceholder
        taskId="JAM-33"
        title="Activity & notifications"
        description="Unread counts, application updates, project joins, and task assignments connect to collaboration-service in JAM-33."
      />
    </RequireAuth>
  );
}
