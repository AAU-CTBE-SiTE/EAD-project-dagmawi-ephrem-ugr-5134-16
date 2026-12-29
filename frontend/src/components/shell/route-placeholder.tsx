import { ArrowLeft } from "lucide-react";
import Link from "next/link";
import { TapeStamp } from "@/components/music/vinyl-art";
import { Button } from "@/components/ui/button";

export function RoutePlaceholder({
  taskId,
  title,
  description,
}: {
  taskId: string;
  title: string;
  description: string;
}) {
  return (
    <section className="mx-auto max-w-[1280px] px-5 py-24 sm:px-8">
      <div className="max-w-xl rounded-[24px] border border-[var(--border)] bg-[var(--surface)] p-8 sm:p-10">
        <TapeStamp>{taskId} · Scheduled next</TapeStamp>
        <h1 className="font-display mt-5 text-3xl font-bold tracking-tight sm:text-4xl">
          {title}
        </h1>
        <p className="mt-3 text-sm leading-relaxed text-[var(--ink-secondary)]">
          {description}
        </p>
        <Button asChild variant="secondary" className="mt-7">
          <Link href="/">
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Back to Explore
          </Link>
        </Button>
      </div>
    </section>
  );
}
