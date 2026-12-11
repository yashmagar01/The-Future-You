import { Link } from "react-router-dom";
import { ArrowRight, Mic, FileText, Gauge, Eye, Clock, Lock } from "lucide-react";
import { Button } from "@/components/ui/button";
import { logEvent, ANALYTICS_EVENTS } from "@/utils/analytics";

const measures = [
  { icon: Gauge, label: "Confidence score", detail: "One number per reflection, tracked over time" },
  { icon: FileText, label: "Filler words", detail: "Counted, with the exact moment they land" },
  { icon: Mic, label: "Pace and clarity", detail: "Words per minute, pauses, dropped endings" },
  { icon: Eye, label: "Posture and eye contact", detail: "Framing and gaze, estimated from the video" },
];

const Hero = () => {
  const scrollToHowItWorks = () => {
    logEvent(ANALYTICS_EVENTS.HERO_CTA_CLICK, { type: "secondary", action: "how_it_works" });
    document.getElementById("how-it-works")?.scrollIntoView({ behavior: "smooth" });
  };

  return (
    <header className="border-b border-border px-4 py-16 sm:py-20 lg:py-24">
      <div className="container mx-auto grid max-w-7xl items-center gap-12 lg:grid-cols-2 lg:gap-16">
        <div className="text-center lg:text-left">
          <h1 className="text-balance text-4xl font-bold leading-[1.1] tracking-tight sm:text-5xl lg:text-6xl">
            Build confidence by hearing yourself clearly.
          </h1>

          <p className="mx-auto mt-6 max-w-xl text-base leading-relaxed text-muted-foreground sm:text-lg lg:mx-0">
            Record a short reflection. The analysis measures how you actually spoke, not how you
            felt about it. Keep the recordings and watch the line move.
          </p>

          <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row lg:justify-start">
            <Button size="lg" className="h-12 px-6 text-base font-medium" asChild>
              <Link to="/waitlist" onClick={() => logEvent(ANALYTICS_EVENTS.HERO_CTA_CLICK, { type: "primary", action: "join_waitlist" })}>
                Join the waitlist
                <ArrowRight className="ml-2 h-4 w-4" aria-hidden="true" />
              </Link>
            </Button>
            <Button size="lg" variant="outline" className="h-12 px-6 text-base font-medium" onClick={scrollToHowItWorks}>
              See what it measures
            </Button>
          </div>

          <p className="mt-6 text-sm text-muted-foreground">
            No public feed. Recordings stay in your account.
          </p>
        </div>

        <div className="rounded-lg border border-border bg-card p-6">
          <div className="flex items-baseline justify-between border-b border-border pb-3">
            <h2 className="text-sm font-semibold">What the analysis measures</h2>
            <span className="text-xs text-muted-foreground">per reflection</span>
          </div>
          <ul className="divide-y divide-border">
            {measures.map((measure) => (
              <li key={measure.label} className="flex gap-3 py-4">
                <measure.icon className="mt-0.5 h-5 w-5 flex-shrink-0 text-foreground" aria-hidden="true" />
                <div>
                  <p className="text-sm font-medium">{measure.label}</p>
                  <p className="mt-0.5 text-sm text-muted-foreground">{measure.detail}</p>
                </div>
              </li>
            ))}
          </ul>
          <p className="border-t border-border pt-3 text-xs text-muted-foreground">
            Example fields from a real report. No invented numbers.
          </p>
        </div>
      </div>
    </header>
  );
};

export default Hero;
