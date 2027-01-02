"use client";

import { useQuery } from "@tanstack/react-query";
import {
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Disc3,
  Search,
  SlidersHorizontal,
  Sparkles,
  X,
} from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import * as React from "react";
import { TapeStamp } from "@/components/music/vinyl-art";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  searchMusicians,
  searchOpportunities,
} from "@/lib/discovery-api";
import {
  COLLABORATION_MODES,
  EXPERIENCE_LEVELS,
  GENRE_SUGGESTIONS,
  ROLE_SUGGESTIONS,
  SKILL_SUGGESTIONS,
  formatEnumLabel,
} from "@/lib/palette";
import type { CollaborationMode, ExperienceLevel } from "@/lib/types";
import { cn } from "@/lib/utils";
import { MusicianCrateCard, OpportunityCrateCard } from "./crate-cards";

type DiscoveryTab = "musicians" | "opportunities";

const PAGE_SIZE = 12;

function isExperienceLevel(val: string | null): val is ExperienceLevel {
  return Boolean(val && (EXPERIENCE_LEVELS as readonly string[]).includes(val));
}

function isCollaborationMode(val: string | null): val is CollaborationMode {
  return Boolean(val && (COLLABORATION_MODES as readonly string[]).includes(val));
}

function toggleValue(list: string[], value: string): string[] {
  const lower = value.toLowerCase();
  return list.some((item) => item.toLowerCase() === lower)
    ? list.filter((item) => item.toLowerCase() !== lower)
    : [...list, value];
}

export function DiscoveryScreen({
  defaultTab = "musicians",
}: {
  defaultTab?: DiscoveryTab;
}) {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  const tab: DiscoveryTab =
    searchParams.get("tab") === "opportunities"
      ? "opportunities"
      : searchParams.get("tab") === "musicians"
        ? "musicians"
        : defaultTab;

  const q = searchParams.get("q") ?? "";
  const roles = searchParams.getAll("role").filter(Boolean);
  const genres = searchParams.getAll("genre").filter(Boolean);
  const skills = searchParams.getAll("skill").filter(Boolean);
  const rawExp = searchParams.get("experienceLevel");
  const experienceLevel = isExperienceLevel(rawExp) ? rawExp : undefined;
  const rawMode = searchParams.get("collaborationMode");
  const collaborationMode = isCollaborationMode(rawMode) ? rawMode : undefined;
  const city = searchParams.get("city") ?? "";
  const country = searchParams.get("country") ?? "";
  const onlyAvailableRoles = searchParams.get("onlyAvailableRoles") === "true";
  const sortBy = searchParams.get("sortBy") ?? "newest";
  const page = Math.max(0, Number.parseInt(searchParams.get("page") ?? "0", 10) || 0);

  const [draftQuery, setDraftQuery] = React.useState(q);
  const [filtersOpen, setFiltersOpen] = React.useState(false);

  React.useEffect(() => {
    setDraftQuery(q);
  }, [q]);

  const updateUrl = React.useCallback(
    (mutate: (next: URLSearchParams) => void, resetPage = true) => {
      const next = new URLSearchParams(searchParams.toString());
      mutate(next);
      if (resetPage) next.set("page", "0");
      const query = next.toString();
      router.replace(query ? `${pathname}?${query}` : pathname, { scroll: false });
    },
    [pathname, router, searchParams]
  );

  const clearFilters = () => {
    const next = new URLSearchParams();
    next.set("tab", tab);
    router.replace(`${pathname}?${next.toString()}`, { scroll: false });
    setDraftQuery("");
  };

  const activeFilterCount =
    roles.length +
    genres.length +
    skills.length +
    (experienceLevel ? 1 : 0) +
    (collaborationMode ? 1 : 0) +
    (city ? 1 : 0) +
    (country ? 1 : 0) +
    (tab === "opportunities" && onlyAvailableRoles ? 1 : 0);

  const musiciansQuery = useQuery({
    queryKey: [
      "discovery",
      "musicians",
      { q, roles, genres, skills, experienceLevel, collaborationMode, city, country, page, sortBy },
    ],
    queryFn: () =>
      searchMusicians({
        q,
        roles,
        genres,
        skills,
        experienceLevel,
        collaborationMode,
        city,
        country,
        page,
        size: PAGE_SIZE,
        sortBy: sortBy === "name" ? "name" : "newest",
      }),
    enabled: tab === "musicians",
  });

  const opportunitiesQuery = useQuery({
    queryKey: [
      "discovery",
      "opportunities",
      {
        q,
        roles,
        genre: genres[0],
        experienceLevel,
        collaborationMode,
        city,
        country,
        onlyAvailableRoles,
        page,
        sortBy,
      },
    ],
    queryFn: () =>
      searchOpportunities({
        q,
        roles,
        genre: genres[0],
        experienceLevel,
        collaborationMode,
        city,
        country,
        status: "OPEN",
        onlyAvailableRoles,
        page,
        size: PAGE_SIZE,
        sortBy:
          sortBy === "deadline" || sortBy === "title" ? sortBy : "newest",
      }),
    enabled: tab === "opportunities",
  });

  const activeQuery = tab === "musicians" ? musiciansQuery : opportunitiesQuery;
  const totalElements = activeQuery.data?.totalElements ?? 0;
  const totalPages = activeQuery.data?.totalPages ?? 0;

  const handleSearchSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    updateUrl((next) => {
      if (draftQuery.trim()) next.set("q", draftQuery.trim());
      else next.delete("q");
    });
  };

  const handlePageChange = (targetPage: number) => {
    updateUrl((next) => next.set("page", String(targetPage)), false);
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const switchTab = (nextTab: DiscoveryTab) => {
    updateUrl((next) => {
      next.set("tab", nextTab);
      next.delete("sortBy");
    });
  };

  return (
    <section className="mx-auto max-w-[1280px] px-5 pt-10 pb-20 sm:px-8 lg:pt-14">
      {/* ─── Editorial Header ─── */}
      <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-end">
        <div>
          <TapeStamp className="mb-4">
            <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
            Live Discovery · {activeQuery.isLoading ? "..." : totalElements}{" "}
            {tab === "musicians" ? "musicians" : "open calls"}
          </TapeStamp>
          <h1 className="font-display text-4xl font-bold tracking-[-0.035em] sm:text-5xl">
            {tab === "musicians" ? "Dig through the players" : "Open calls & sessions"}
          </h1>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <div
            role="tablist"
            aria-label="Discovery view"
            className="inline-flex rounded-full border border-[var(--border)] bg-[var(--surface-soft)] p-1"
          >
            <button
              type="button"
              role="tab"
              aria-selected={tab === "musicians"}
              onClick={() => switchTab("musicians")}
              className={cn(
                "cursor-pointer rounded-full px-4 py-1.5 text-xs font-medium transition-all",
                tab === "musicians"
                  ? "bg-[var(--ink)] text-[var(--bg)] shadow-sm"
                  : "text-[var(--ink-secondary)] hover:text-[var(--ink)]"
              )}
            >
              Musicians
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={tab === "opportunities"}
              onClick={() => switchTab("opportunities")}
              className={cn(
                "cursor-pointer rounded-full px-4 py-1.5 text-xs font-medium transition-all",
                tab === "opportunities"
                  ? "bg-[var(--ink)] text-[var(--bg)] shadow-sm"
                  : "text-[var(--ink-secondary)] hover:text-[var(--ink)]"
              )}
            >
              Open Calls
            </button>
          </div>

          <Button asChild variant="secondary" size="sm">
            <Link href="/ai-match">
              <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
              Ask AI Match
            </Link>
          </Button>
        </div>
      </div>

      {/* ─── Streamlined Search & Filter Bar ─── */}
      <search className="mt-8 block">
        <form
          onSubmit={handleSearchSubmit}
          className="flex flex-wrap items-center gap-2.5"
        >
          <div className="relative min-w-[220px] flex-1">
            <Search
              aria-hidden="true"
              className="pointer-events-none absolute top-1/2 left-4 h-4 w-4 -translate-y-1/2 text-[var(--ink-muted)]"
            />
            <Input
              type="search"
              value={draftQuery}
              onChange={(e) => setDraftQuery(e.target.value)}
              placeholder={
                tab === "musicians"
                  ? "Search names, bio notes, instruments..."
                  : "Search session titles, vibe, description..."
              }
              aria-label="Search query"
              className="rounded-full pl-11 pr-4"
            />
          </div>

          <Button type="submit" size="default">
            Search
          </Button>

          <Button
            type="button"
            variant={filtersOpen || activeFilterCount > 0 ? "secondary" : "outline"}
            onClick={() => setFiltersOpen((prev) => !prev)}
            aria-expanded={filtersOpen}
          >
            <SlidersHorizontal className="h-4 w-4" aria-hidden="true" />
            Filters
            {activeFilterCount > 0 && (
              <span className="ml-0.5 inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-[var(--ink)] px-1.5 font-mono text-[10px] text-[var(--bg)]">
                {activeFilterCount}
              </span>
            )}
          </Button>

          <select
            aria-label="Sort results"
            value={sortBy}
            onChange={(e) =>
              updateUrl((next) => next.set("sortBy", e.target.value))
            }
            className="h-10 cursor-pointer rounded-full border border-[var(--border)] bg-[var(--surface-soft)] px-4 font-mono text-[11px] uppercase tracking-[0.06em] text-[var(--ink)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ring)]"
          >
            <option value="newest">Sort: Newest</option>
            {tab === "musicians" ? (
              <option value="name">Sort: Name</option>
            ) : (
              <>
                <option value="deadline">Sort: Deadline</option>
                <option value="title">Sort: Title</option>
              </>
            )}
          </select>
        </form>

        {/* Expandable tactile filter drawer */}
        {filtersOpen && (
          <div className="mt-4 space-y-5 rounded-[24px] border border-[var(--border-strong)] bg-[var(--bg-elevated)] p-6">
            <div>
              <p className="mb-2 font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]">
                Musical Roles
              </p>
              <div className="flex flex-wrap gap-1.5">
                {ROLE_SUGGESTIONS.map((role) => {
                  const active = roles.includes(role);
                  return (
                    <button
                      key={role}
                      type="button"
                      onClick={() =>
                        updateUrl((next) => {
                          next.delete("role");
                          toggleValue(roles, role).forEach((v) =>
                            next.append("role", v)
                          );
                        })
                      }
                      className={cn(
                        "cursor-pointer rounded-full border px-3 py-1 font-mono text-[11px] uppercase tracking-[0.05em] transition-colors",
                        active
                          ? "border-[var(--ink)] bg-[var(--ink)] text-[var(--bg)]"
                          : "border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--ink)]"
                      )}
                    >
                      {role}
                    </button>
                  );
                })}
              </div>
            </div>

            <div>
              <p className="mb-2 font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]">
                Genres{" "}
                {tab === "opportunities" && (
                  <span className="normal-case tracking-normal">
                    (single primary genre on open calls)
                  </span>
                )}
              </p>
              <div className="flex flex-wrap gap-1.5">
                {GENRE_SUGGESTIONS.map((genre) => {
                  const active =
                    tab === "opportunities"
                      ? genres[0]?.toLowerCase() === genre.toLowerCase()
                      : genres.some(
                          (g) => g.toLowerCase() === genre.toLowerCase()
                        );
                  return (
                    <button
                      key={genre}
                      type="button"
                      onClick={() =>
                        updateUrl((next) => {
                          next.delete("genre");
                          if (tab === "opportunities") {
                            if (!active) next.append("genre", genre);
                          } else {
                            toggleValue(genres, genre).forEach((v) =>
                              next.append("genre", v)
                            );
                          }
                        })
                      }
                      className={cn(
                        "cursor-pointer rounded-full border px-3 py-1 text-xs transition-colors",
                        active
                          ? "border-[var(--ink)] bg-[var(--ink)] text-[var(--bg)]"
                          : "border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--ink)]"
                      )}
                    >
                      {genre}
                    </button>
                  );
                })}
              </div>
            </div>

            {tab === "musicians" && (
              <div>
                <p className="mb-2 font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]">
                  Skills &amp; DAWs
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {SKILL_SUGGESTIONS.map((skill) => {
                    const active = skills.some(
                      (s) => s.toLowerCase() === skill.toLowerCase()
                    );
                    return (
                      <button
                        key={skill}
                        type="button"
                        onClick={() =>
                          updateUrl((next) => {
                            next.delete("skill");
                            toggleValue(skills, skill).forEach((v) =>
                              next.append("skill", v)
                            );
                          })
                        }
                        className={cn(
                          "cursor-pointer rounded-full border px-3 py-1 font-mono text-[11px] transition-colors",
                          active
                            ? "border-[var(--ink)] bg-[var(--ink)] text-[var(--bg)]"
                            : "border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)] hover:border-[var(--border-strong)] hover:text-[var(--ink)]"
                        )}
                      >
                        {skill}
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
              <div>
                <p className="mb-2 font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]">
                  Experience
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {EXPERIENCE_LEVELS.map((level) => {
                    const active = experienceLevel === level;
                    return (
                      <button
                        key={level}
                        type="button"
                        onClick={() =>
                          updateUrl((next) => {
                            if (active) next.delete("experienceLevel");
                            else next.set("experienceLevel", level);
                          })
                        }
                        className={cn(
                          "cursor-pointer rounded-full border px-2.5 py-1 font-mono text-[10px] uppercase transition-colors",
                          active
                            ? "border-[var(--ink)] bg-[var(--ink)] text-[var(--bg)]"
                            : "border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)]"
                        )}
                      >
                        {formatEnumLabel(level)}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <p className="mb-2 font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]">
                  Mode
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {COLLABORATION_MODES.map((mode) => {
                    const active = collaborationMode === mode;
                    return (
                      <button
                        key={mode}
                        type="button"
                        onClick={() =>
                          updateUrl((next) => {
                            if (active) next.delete("collaborationMode");
                            else next.set("collaborationMode", mode);
                          })
                        }
                        className={cn(
                          "cursor-pointer rounded-full border px-2.5 py-1 font-mono text-[10px] uppercase transition-colors",
                          active
                            ? "border-[var(--ink)] bg-[var(--ink)] text-[var(--bg)]"
                            : "border-[var(--border)] bg-[var(--surface-soft)] text-[var(--ink-secondary)]"
                        )}
                      >
                        {formatEnumLabel(mode)}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <label
                  htmlFor="filter-city"
                  className="mb-2 block font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]"
                >
                  City
                </label>
                <Input
                  id="filter-city"
                  placeholder="Any city"
                  value={city}
                  onChange={(e) =>
                    updateUrl((next) => {
                      if (e.target.value.trim()) next.set("city", e.target.value);
                      else next.delete("city");
                    })
                  }
                  className="h-9 rounded-full text-xs"
                />
              </div>

              <div>
                <label
                  htmlFor="filter-country"
                  className="mb-2 block font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]"
                >
                  Country
                </label>
                <Input
                  id="filter-country"
                  placeholder="Any country"
                  value={country}
                  onChange={(e) =>
                    updateUrl((next) => {
                      if (e.target.value.trim()) {
                        next.set("country", e.target.value);
                      } else {
                        next.delete("country");
                      }
                    })
                  }
                  className="h-9 rounded-full text-xs"
                />
              </div>
            </div>

            {tab === "opportunities" && (
              <label className="inline-flex cursor-pointer items-center gap-2 text-xs text-[var(--ink-secondary)]">
                <input
                  type="checkbox"
                  checked={onlyAvailableRoles}
                  onChange={(e) =>
                    updateUrl((next) => {
                      if (e.target.checked) next.set("onlyAvailableRoles", "true");
                      else next.delete("onlyAvailableRoles");
                    })
                  }
                  className="h-4 w-4 rounded accent-[var(--accent)]"
                />
                Only show opportunities with unfilled roles
              </label>
            )}
          </div>
        )}

        {/* Active filter chip strip */}
        {(activeFilterCount > 0 || q) && (
          <div className="mt-4 flex flex-wrap items-center gap-1.5">
            {q && (
              <button
                type="button"
                onClick={() => updateUrl((next) => next.delete("q"))}
                className="inline-flex cursor-pointer items-center gap-1 rounded-full border border-[var(--border-strong)] bg-[var(--surface-soft)] px-2.5 py-1 text-xs text-[var(--ink)]"
              >
                &ldquo;{q}&rdquo;
                <X className="h-3 w-3" aria-hidden="true" />
              </button>
            )}
            {roles.map((r) => (
              <button
                key={`role-${r}`}
                type="button"
                onClick={() =>
                  updateUrl((next) => {
                    next.delete("role");
                    roles
                      .filter((item) => item !== r)
                      .forEach((v) => next.append("role", v));
                  })
                }
                className="inline-flex cursor-pointer items-center gap-1 rounded-full border border-[var(--border-strong)] bg-[var(--surface-soft)] px-2.5 py-1 font-mono text-[10px] uppercase text-[var(--ink)]"
              >
                {r}
                <X className="h-3 w-3" aria-hidden="true" />
              </button>
            ))}
            {genres.map((g) => (
              <button
                key={`genre-${g}`}
                type="button"
                onClick={() =>
                  updateUrl((next) => {
                    next.delete("genre");
                    genres
                      .filter((item) => item !== g)
                      .forEach((v) => next.append("genre", v));
                  })
                }
                className="inline-flex cursor-pointer items-center gap-1 rounded-full border border-[var(--border-strong)] bg-[var(--surface-soft)] px-2.5 py-1 text-xs text-[var(--ink)]"
              >
                {g}
                <X className="h-3 w-3" aria-hidden="true" />
              </button>
            ))}
            <button
              type="button"
              onClick={clearFilters}
              className="ml-1 cursor-pointer font-mono text-[11px] uppercase tracking-[0.06em] text-[var(--ink-muted)] hover:text-[var(--ink)]"
            >
              Clear all
            </button>
          </div>
        )}
      </search>

      {/* ─── Results Area (Varied Masonry / Editorial Feed) ─── */}
      <div className="mt-10">
        {activeQuery.isLoading ? (
          <div
            aria-label="Loading results"
            className="columns-1 gap-7 space-y-7 md:columns-2 lg:columns-3"
          >
            {[360, 220, 310, 240, 340, 260].map((h, i) => (
              <div
                key={i}
                style={{ height: `${h}px` }}
                className="break-inside-avoid animate-pulse rounded-[24px] border border-[var(--border)] bg-[var(--surface)]"
              />
            ))}
          </div>
        ) : activeQuery.isError ? (
          <div
            role="alert"
            className="mx-auto max-w-lg rounded-[24px] border border-[var(--status-closed-border)] bg-[var(--status-closed-bg)] p-8 text-center text-[var(--status-closed-fg)]"
          >
            <AlertCircle className="mx-auto h-6 w-6" aria-hidden="true" />
            <h2 className="font-display mt-3 text-xl font-bold">
              Signal dropped
            </h2>
            <p className="mt-1.5 text-xs">
              {activeQuery.error instanceof Error
                ? activeQuery.error.message
                : "Could not load discovery results."}
            </p>
            <Button
              variant="secondary"
              size="sm"
              className="mt-5"
              onClick={() => activeQuery.refetch()}
            >
              Retry
            </Button>
          </div>
        ) : tab === "musicians" ? (
          musiciansQuery.data && musiciansQuery.data.content.length > 0 ? (
            <div className="columns-1 gap-7 space-y-7 md:columns-2 lg:columns-3">
              {musiciansQuery.data.content.map((musician, idx) => {
                const variant =
                  idx % 5 === 0
                    ? "tall"
                    : idx % 3 === 1
                      ? "compact"
                      : "poster";
                return (
                  <MusicianCrateCard
                    key={musician.id}
                    musician={musician}
                    variant={variant}
                  />
                );
              })}
            </div>
          ) : (
            <EmptyState
              label="No musicians matched this groove."
              onReset={clearFilters}
            />
          )
        ) : opportunitiesQuery.data &&
          opportunitiesQuery.data.content.length > 0 ? (
          <div className="grid grid-cols-1 gap-7 lg:grid-cols-12">
            {opportunitiesQuery.data.content.map((opp, idx) => (
              <div
                key={opp.id}
                className={cn(
                  idx === 0
                    ? "lg:col-span-12"
                    : idx % 3 === 1
                      ? "lg:col-span-7"
                      : idx % 3 === 2
                        ? "lg:col-span-5 lg:mt-6"
                        : "lg:col-span-6"
                )}
              >
                <OpportunityCrateCard opportunity={opp} featured={idx === 0} />
              </div>
            ))}
          </div>
        ) : (
          <EmptyState
            label="No open calls matched these filters."
            onReset={clearFilters}
          />
        )}
      </div>

      {/* ─── Minimal Pagination ─── */}
      {totalPages > 1 && (
        <nav
          aria-label="Pagination"
          className="mt-14 flex items-center justify-center gap-3"
        >
          <Button
            variant="secondary"
            size="sm"
            disabled={!activeQuery.data?.hasPrevious}
            onClick={() => handlePageChange(Math.max(0, page - 1))}
          >
            <ChevronLeft className="h-4 w-4" aria-hidden="true" />
            Previous
          </Button>
          <span className="font-mono text-xs text-[var(--ink-secondary)]">
            Page {page + 1} of {totalPages}
          </span>
          <Button
            variant="secondary"
            size="sm"
            disabled={!activeQuery.data?.hasNext}
            onClick={() => handlePageChange(page + 1)}
          >
            Next
            <ChevronRight className="h-4 w-4" aria-hidden="true" />
          </Button>
        </nav>
      )}
    </section>
  );
}

function EmptyState({
  label,
  onReset,
}: {
  label: string;
  onReset: () => void;
}) {
  return (
    <div className="mx-auto flex max-w-md flex-col items-center rounded-[28px] border border-dashed border-[var(--border-strong)] bg-[var(--bg-elevated)] px-8 py-16 text-center">
      <Disc3
        aria-hidden="true"
        className="h-10 w-10 text-[var(--ink-muted)]/60"
      />
      <h2 className="font-display mt-4 text-2xl font-bold tracking-tight">
        {label}
      </h2>
      <p className="mt-2 text-xs leading-relaxed text-[var(--ink-secondary)]">
        Try loosening a filter, switching collaboration modes, or describing your
        idea in plain English with AI Match.
      </p>
      <div className="mt-6 flex flex-wrap justify-center gap-2">
        <Button size="sm" onClick={onReset}>
          Reset filters
        </Button>
        <Button asChild variant="secondary" size="sm">
          <Link href="/ai-match">
            <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
            Try AI Match
          </Link>
        </Button>
      </div>
    </div>
  );
}
