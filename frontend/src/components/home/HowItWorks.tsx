import { Upload, Brain, TrendingUp, ArrowRight, CheckCircle2 } from "lucide-react";
import { cn } from "@/lib/utils";

const HowItWorks = () => {
  const steps = [
    {
      icon: Upload,
      step: "01",
      title: "Upload Video",
      subtitle: "5-10 min reflection",
      description: "Record directly or upload your daily reflection video securely. We support all major formats.",
      bullets: ["Webcam or file upload", "Private & secure", "Instant processing"],
    },
    {
      icon: Brain,
      step: "02",
      title: "AI Analysis",
      subtitle: "Instant feedback",
      description: "Our AI analyzes your speech patterns, tone, and body language to identify key areas for growth.",
      bullets: ["Voice analysis", "Posture detection", "Sentiment tracking"],
    },
    {
      icon: TrendingUp,
      step: "03",
      title: "Get Insights",
      subtitle: "Actionable goals",
      description: "Receive a personalized report with specific tips and exercises to improve your communication skills.",
      bullets: ["Confidence score", "Improvement tips", "Progress tracking"],
    }
  ];

  return (
    <section id="how-it-works" className="py-24 px-4">
      <div className="container mx-auto max-w-7xl">
        <div className="text-center mb-24">
          <h2 className="text-4xl md:text-5xl font-bold mb-6 tracking-tight text-foreground">
            How It <span className="text-primary">Works</span>
          </h2>
          <p className="text-muted-foreground text-lg md:text-xl max-w-2xl mx-auto leading-relaxed">
            Three simple steps to transform your communication skills.
          </p>
        </div>

        <div className="grid md:grid-cols-3 gap-8 lg:gap-12">
          
          {steps.map((step, index) => {
            const Icon = step.icon;
            return (
              <div key={index} className="flex flex-col gap-4">
                {/* Step Number - inline, not absolute badge */}
                <div className="flex items-center gap-2 text-xs font-semibold text-primary">
                  <span>{step.step}</span>
                  <span className="text-muted-foreground/40">{step.title}</span>
                </div>

                {/* Card */}
                <div className="p-8 rounded-lg bg-card border border-border hover:border-primary/50 transition-colors duration-150">
                  {/* Icon */}
                  <div className="w-16 h-16 rounded-lg mx-auto mb-6 flex items-center justify-center bg-secondary">
                    <Icon className="w-8 h-8 text-primary" />
                  </div>

                  <div className="text-center">
                    <div className="inline-block px-3 py-1 rounded-md text-xs font-semibold mb-4 bg-secondary text-primary">
                      {step.subtitle}
                    </div>
                    <p className="text-muted-foreground mb-8 leading-relaxed">
                      {step.description}
                    </p>

                    {/* Details */}
                    <div className="pt-6 border-t border-border">
                      <ul className="space-y-3 text-left">
                        {step.bullets.map((bullet, idx) => (
                          <li key={idx} className="flex items-center gap-3 text-sm font-medium text-muted-foreground">
                            <CheckCircle2 className="w-4 h-4 flex-shrink-0 text-primary" />
                            {bullet}
                          </li>
                        ))}
                      </ul>
                    </div>
                  </div>
                </div>

                {/* Mobile Arrow */}
                {index < steps.length - 1 && (
                  <div className="md:hidden flex justify-center my-8 text-muted-foreground/40">
                    <ArrowRight className="w-8 h-8 rotate-90" />
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
};

export default HowItWorks;
