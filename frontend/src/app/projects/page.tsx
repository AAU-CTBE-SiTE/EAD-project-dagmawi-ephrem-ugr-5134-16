import { RequireAuth } from "@/components/auth/require-auth";
import { RoutePlaceholder } from "@/components/shell/route-placeholder";

export default function ProjectsPage() {
  return (
    <RequireAuth>
      <RoutePlaceholder
        taskId="JAM-33"
        title="Collaboration sessions"
        description="Session rooms, collaborators, visibility/lifecycle controls, and shared task checklists wire into collaboration-service in JAM-33."
      />
    </RequireAuth>
  );
}
