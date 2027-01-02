import { Suspense } from "react";
import { RequireAuth } from "@/components/auth/require-auth";
import { DiscoveryScreen } from "@/components/discovery/discovery-screen";

export default function OpportunitiesPage() {
  return (
    <RequireAuth>
      <Suspense fallback={null}>
        <DiscoveryScreen defaultTab="opportunities" />
      </Suspense>
    </RequireAuth>
  );
}
