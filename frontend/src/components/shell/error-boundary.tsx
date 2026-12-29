"use client";

import { AlertTriangle, RotateCcw } from "lucide-react";
import * as React from "react";
import { Button } from "@/components/ui/button";

interface State {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends React.Component<
  { children: React.ReactNode },
  State
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false, message: "" };
  }

  static getDerivedStateFromError(error: Error): State {
    return {
      hasError: true,
      message: error.message || "An unexpected interface error occurred.",
    };
  }

  componentDidCatch(error: Error, info: React.ErrorInfo) {
    console.error("JamBridge UI error boundary caught:", error, info);
  }

  render() {
    if (!this.state.hasError) {
      return this.props.children;
    }
    return (
      <div className="mx-auto flex max-w-lg flex-col items-center justify-center px-6 py-28 text-center">
        <span className="mb-5 flex h-12 w-12 items-center justify-center rounded-full border border-[var(--status-closed-border)] bg-[var(--status-closed-bg)] text-[var(--status-closed-fg)]">
          <AlertTriangle className="h-5 w-5" aria-hidden="true" />
        </span>
        <h1 className="font-display text-2xl font-bold tracking-tight">
          Lost the signal
        </h1>
        <p className="mt-2 text-sm text-[var(--ink-secondary)]">
          {this.state.message}
        </p>
        <Button
          className="mt-6"
          onClick={() => this.setState({ hasError: false, message: "" })}
        >
          <RotateCcw className="h-4 w-4" aria-hidden="true" />
          Try again
        </Button>
      </div>
    );
  }
}
