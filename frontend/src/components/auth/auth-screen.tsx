"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import {
  AlertCircle,
  ArrowRight,
  Disc3,
  Eye,
  EyeOff,
  Loader2,
  ShieldCheck,
} from "lucide-react";
import { useRouter, useSearchParams } from "next/navigation";
import * as React from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import {
  TapeStamp,
  VinylSleeve,
  WaveformStrip,
} from "@/components/music/vinyl-art";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api-client";
import {
  applyApiErrorsToForm,
  emailSchema,
  passwordSchema,
} from "@/lib/form-helpers";
import { cn } from "@/lib/utils";
import { useAuth } from "./auth-context";
import { sanitizeNextPath } from "./require-auth";

type AuthMode = "login" | "register";

const loginSchema = z.object({
  email: emailSchema,
  password: z.string().min(1, "Password is required"),
});

const registerSchema = z.object({
  email: emailSchema,
  password: passwordSchema,
});

type AuthFormValues = z.infer<typeof loginSchema>;

const encoder = new TextEncoder();

export function AuthScreen() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { login, register: registerAccount, isAuthenticated, isLoading } = useAuth();

  const initialMode: AuthMode =
    searchParams.get("mode") === "register" ? "register" : "login";
  const nextPath = sanitizeNextPath(searchParams.get("next"));

  const [mode, setMode] = React.useState<AuthMode>(initialMode);
  const [showPassword, setShowPassword] = React.useState(false);
  const [serverError, setServerError] = React.useState<string | null>(null);
  const headingRef = React.useRef<HTMLHeadingElement>(null);
  const redirectingAfterSubmit = React.useRef(false);

  const schema = mode === "register" ? registerSchema : loginSchema;

  const {
    register,
    handleSubmit,
    watch,
    setError,
    clearErrors,
    formState: { errors, isSubmitting },
  } = useForm<AuthFormValues>({
    resolver: zodResolver(schema),
    mode: "onBlur",
    reValidateMode: "onChange",
    defaultValues: { email: "", password: "" },
  });

  const passwordValue = watch("password") ?? "";
  const passwordBytes = encoder.encode(passwordValue).length;
  const passwordMeterPct = Math.min(100, Math.round((passwordValue.length / 16) * 100));

  // If already signed in before submitting, head straight to destination.
  React.useEffect(() => {
    if (!isLoading && isAuthenticated && !redirectingAfterSubmit.current) {
      router.replace(nextPath);
    }
  }, [isLoading, isAuthenticated, nextPath, router]);

  const switchMode = (nextMode: AuthMode) => {
    setMode(nextMode);
    setServerError(null);
    clearErrors();
    setShowPassword(false);
    headingRef.current?.focus();
  };

  const onSubmit = async (values: AuthFormValues) => {
    setServerError(null);
    try {
      redirectingAfterSubmit.current = true;
      if (mode === "register") {
        await registerAccount({ email: values.email.trim(), password: values.password });
        router.replace(nextPath !== "/" ? nextPath : "/profile");
      } else {
        await login({ email: values.email.trim(), password: values.password });
        router.replace(nextPath);
      }
    } catch (error) {
      redirectingAfterSubmit.current = false;
      const mappedFields = applyApiErrorsToForm(error, setError);
      if (!mappedFields) {
        if (error instanceof ApiError) {
          setServerError(error.message);
        } else {
          setServerError("Unable to reach JamBridge right now. Please try again.");
        }
      }
    }
  };

  const passwordErrorId = "auth-password-error";
  const passwordHelpId = "auth-password-help";
  const emailErrorId = "auth-email-error";

  return (
    <section className="relative mx-auto max-w-[1280px] px-5 pt-10 pb-20 sm:px-8 lg:pt-16">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-x-0 top-0 -z-10 h-[520px] bg-[radial-gradient(ellipse_55%_50%_at_25%_25%,var(--accent-soft),transparent_72%)]"
      />

      <div className="grid grid-cols-1 items-center gap-12 lg:grid-cols-12 lg:gap-10">
        {/* Left: Editorial Listening-Room Collage */}
        <div className="relative hidden lg:col-span-6 lg:block">
          <div className="relative mx-auto max-w-[540px] pr-6">
            <TapeStamp className="mb-5">
              <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
              Backstage Pass · RS256 Stateless
            </TapeStamp>

            <h2 className="font-display text-[clamp(2.25rem,3.8vw,3.35rem)] leading-[1.02] font-bold tracking-[-0.035em] text-[var(--ink)]">
              Your next collaborator is already recording.
            </h2>

            <p className="mt-4 max-w-md text-sm leading-relaxed text-[var(--ink-secondary)]">
              Step into a quiet, independent space to share what you play, join
              open sessions, and move rough demos toward a finished record.
            </p>

            {/* Staggered tactile vinyl + floating backstage pass */}
            <div className="relative mt-10 h-[310px]">
              <div className="group absolute top-0 left-0 z-10 w-[56%] -rotate-3 transition-transform duration-500 hover:rotate-0 hover:-translate-y-1.5">
                <VinylSleeve
                  palette="emerald"
                  initials="JB"
                  label="Side A · Night Sessions"
                  sublabel="94 BPM · Open Collab"
                  className="aspect-square"
                />
              </div>

              {/* Floating backstage session slip */}
              <div className="absolute right-0 bottom-3 z-20 w-[64%] rotate-[1.8deg] rounded-[22px] border border-[var(--border-strong)] bg-[var(--bg-elevated)]/95 p-5 shadow-[0_24px_50px_-20px_rgba(0,0,0,0.65)] backdrop-blur-md">
                <div className="flex items-center justify-between gap-2">
                  <Badge variant="open">Live Room</Badge>
                  <span className="font-mono text-[10px] tracking-[0.1em] uppercase text-[var(--ink-muted)]">
                    Track 03
                  </span>
                </div>
                <p className="font-display mt-3 text-lg font-bold tracking-tight">
                  Velvet Groove EP
                </p>
                <p className="mt-0.5 text-xs text-[var(--ink-secondary)]">
                  Rhodes pocket ready · seeking bassist
                </p>
                <WaveformStrip
                  bars={[20, 48, 72, 60, 88, 52, 92, 66, 40, 76, 58, 34, 80, 50, 32, 64, 44, 28]}
                  progress={0.62}
                  className="mt-4 h-7"
                  accentClassName="bg-[#6ee7b7]"
                />
              </div>
            </div>
          </div>
        </div>

        {/* Right: Tactile Auth Panel */}
        <div className="lg:col-span-5 lg:col-start-8">
          <div className="relative overflow-hidden rounded-[28px] border border-[var(--border-strong)] bg-[var(--surface)] p-6 shadow-[0_24px_60px_-28px_rgba(0,0,0,0.55)] sm:p-8">
            {/* Subtle top wave groove accent */}
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-x-0 top-0 h-px bg-gradient-to-r from-transparent via-[var(--ink)]/25 to-transparent"
            />

            {/* Segmented Mode Switcher */}
            <div
              role="tablist"
              aria-label="Authentication mode"
              className="mb-7 grid grid-cols-2 gap-1 rounded-full border border-[var(--border)] bg-[var(--surface-soft)] p-1"
            >
              <button
                type="button"
                role="tab"
                aria-selected={mode === "login"}
                onClick={() => switchMode("login")}
                className={cn(
                  "cursor-pointer rounded-full py-2 text-xs font-medium transition-all duration-150",
                  mode === "login"
                    ? "bg-[var(--ink)] text-[var(--bg)] shadow-sm"
                    : "text-[var(--ink-secondary)] hover:text-[var(--ink)]"
                )}
              >
                Sign in
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={mode === "register"}
                onClick={() => switchMode("register")}
                className={cn(
                  "cursor-pointer rounded-full py-2 text-xs font-medium transition-all duration-150",
                  mode === "register"
                    ? "bg-[var(--ink)] text-[var(--bg)] shadow-sm"
                    : "text-[var(--ink-secondary)] hover:text-[var(--ink)]"
                )}
              >
                Create account
              </button>
            </div>

            <h1
              ref={headingRef}
              tabIndex={-1}
              id="auth-form-heading"
              className="font-display text-2xl font-bold tracking-tight text-[var(--ink)] focus:outline-none sm:text-[28px]"
            >
              {mode === "login" ? "Welcome back" : "Claim your spot"}
            </h1>
            <p className="mt-1.5 text-sm text-[var(--ink-secondary)]">
              {mode === "login"
                ? "Sign in with your JamBridge credentials to step back into your sessions."
                : "Start with just your email and password — build your musician profile next."}
            </p>

            {nextPath !== "/" && (
              <p className="mt-3 inline-flex items-center gap-1.5 rounded-full border border-[var(--border)] bg-[var(--surface-soft)] px-3 py-1 font-mono text-[10px] tracking-[0.06em] text-[var(--ink-secondary)]">
                <Disc3 className="h-3 w-3" aria-hidden="true" />
                Returns to {nextPath}
              </p>
            )}

            {serverError && (
              <div
                role="alert"
                aria-live="polite"
                className="mt-5 flex items-start gap-2.5 rounded-2xl border border-[var(--status-closed-border)] bg-[var(--status-closed-bg)] px-4 py-3 text-xs leading-relaxed text-[var(--status-closed-fg)]"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{serverError}</span>
              </div>
            )}

            <form
              method="post"
              aria-labelledby="auth-form-heading"
              noValidate
              onSubmit={handleSubmit(onSubmit)}
              className="mt-6 space-y-5"
            >
              <div>
                <label
                  htmlFor="auth-email"
                  className="mb-1.5 block text-xs font-medium text-[var(--ink-secondary)]"
                >
                  Email <span aria-hidden="true" className="text-[var(--ink-muted)]">*</span>
                </label>
                <Input
                  id="auth-email"
                  type="email"
                  autoComplete="email"
                  autoCorrect="off"
                  autoCapitalize="none"
                  spellCheck={false}
                  enterKeyHint="next"
                  required
                  placeholder="you@studio.com"
                  aria-invalid={errors.email ? "true" : undefined}
                  aria-describedby={errors.email ? emailErrorId : undefined}
                  {...register("email")}
                />
                {errors.email && (
                  <p
                    id={emailErrorId}
                    role="alert"
                    className="mt-1.5 text-xs text-[var(--status-closed-fg)]"
                  >
                    {errors.email.message}
                  </p>
                )}
              </div>

              <div>
                <label
                  htmlFor="auth-password"
                  className="mb-1.5 block text-xs font-medium text-[var(--ink-secondary)]"
                >
                  Password <span aria-hidden="true" className="text-[var(--ink-muted)]">*</span>
                </label>
                <div className="relative">
                  <Input
                    id="auth-password"
                    type={showPassword ? "text" : "password"}
                    autoComplete={
                      mode === "register" ? "new-password" : "current-password"
                    }
                    enterKeyHint="done"
                    required
                    placeholder={
                      mode === "register"
                        ? "At least 8 characters"
                        : "Enter your password"
                    }
                    className="pr-11"
                    aria-invalid={errors.password ? "true" : undefined}
                    aria-describedby={
                      mode === "register"
                        ? errors.password
                          ? `${passwordHelpId} ${passwordErrorId}`
                          : passwordHelpId
                        : errors.password
                          ? passwordErrorId
                          : undefined
                    }
                    {...register("password")}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-pressed={showPassword}
                    aria-label={showPassword ? "Hide password" : "Show password"}
                    className="absolute inset-y-0 right-1 flex w-9 cursor-pointer items-center justify-center rounded-full text-[var(--ink-muted)] transition-colors hover:text-[var(--ink)]"
                  >
                    {showPassword ? (
                      <EyeOff className="h-4 w-4" aria-hidden="true" />
                    ) : (
                      <Eye className="h-4 w-4" aria-hidden="true" />
                    )}
                  </button>
                </div>

                {mode === "register" && (
                  <div id={passwordHelpId} className="mt-2 space-y-1.5">
                    <div
                      aria-hidden="true"
                      className="h-1 w-full overflow-hidden rounded-full bg-[var(--surface-soft)]"
                    >
                      <div
                        className={cn(
                          "h-full rounded-full transition-all duration-200",
                          passwordBytes > 72
                            ? "bg-[var(--status-closed-fg)]"
                            : passwordValue.length >= 12
                              ? "bg-[#6ee7b7]"
                              : passwordValue.length >= 8
                                ? "bg-[#f6b970]"
                                : "bg-[var(--ink-muted)]/50"
                        )}
                        style={{ width: `${passwordValue ? passwordMeterPct : 0}%` }}
                      />
                    </div>
                    <div className="flex items-center justify-between font-mono text-[10px] text-[var(--ink-muted)]">
                      <span>Min 8 chars · BCrypt hashed</span>
                      <span
                        className={
                          passwordBytes > 72
                            ? "text-[var(--status-closed-fg)]"
                            : undefined
                        }
                      >
                        {passwordBytes}/72 bytes
                      </span>
                    </div>
                  </div>
                )}

                {errors.password && (
                  <p
                    id={passwordErrorId}
                    role="alert"
                    className="mt-1.5 text-xs text-[var(--status-closed-fg)]"
                  >
                    {errors.password.message}
                  </p>
                )}
              </div>

              <Button
                type="submit"
                size="lg"
                disabled={isSubmitting}
                className="w-full"
              >
                {isSubmitting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    {mode === "login" ? "Signing in..." : "Creating account..."}
                  </>
                ) : (
                  <>
                    {mode === "login" ? "Sign in" : "Create account"}
                    <ArrowRight className="h-4 w-4" aria-hidden="true" />
                  </>
                )}
              </Button>
            </form>

            <div className="mt-6 flex items-center gap-2 border-t border-[var(--border)] pt-4 text-[11px] text-[var(--ink-muted)]">
              <ShieldCheck className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
              <span>
                Passwords are salted &amp; BCrypt-hashed. Sessions use signed
                RS256 tokens verified across every service.
              </span>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
