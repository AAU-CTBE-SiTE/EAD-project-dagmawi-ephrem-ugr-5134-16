import { RequireAuth } from "@/components/auth/require-auth";
import { RoutePlaceholder } from "@/components/shell/route-placeholder";

export default function AiMatchPage() {
  return (
    <RequireAuth>
      <RoutePlaceholder
        taskId="JAM-34"
        title="AI Match music scout"
        description="Natural-language queries, extracted vibe chips, grounded match explanations, refinement suggestions, and offline fallback connect to ai-discovery-service in JAM-34."
      />
    </RequireAuth>
  );
}
