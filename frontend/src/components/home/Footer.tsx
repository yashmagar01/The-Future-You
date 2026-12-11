import { Link } from "react-router-dom";
import { Github, Twitter, Linkedin, Mail } from "lucide-react";

const footerLinks = [
  {
    heading: "Product",
    links: [
      { label: "Record a reflection", href: "/record" },
      { label: "Gallery", href: "/gallery" },
      { label: "Dashboard", href: "/dashboard" },
      { label: "Learn", href: "/learn" },
    ],
  },
  {
    heading: "Company",
    links: [
      { label: "About", href: "/about" },
      { label: "Contact", href: "/contact" },
      { label: "Join the waitlist", href: "/waitlist" },
    ],
  },
  {
    heading: "Legal",
    links: [
      { label: "Privacy Policy", href: "/privacy-policy" },
      { label: "Terms of Service", href: "/terms" },
    ],
  },
];

const socialLinks = [
  { icon: Github, href: "https://github.com/yashmagar01", label: "GitHub" },
  { icon: Twitter, href: "https://x.com/yashmag50534849", label: "X (Twitter)" },
  { icon: Linkedin, href: "https://www.linkedin.com/in/yash-magar/", label: "LinkedIn" },
  { icon: Mail, href: "mailto:yashajaymagar10@gmail.com", label: "Email" },
];

const Footer = () => {
  return (
    <footer className="border-t border-border bg-muted/30" role="contentinfo" aria-label="Site footer">
      <div className="container mx-auto max-w-7xl px-4 py-12">
        <div className="grid grid-cols-2 gap-8 md:grid-cols-4">
          <div className="col-span-2 md:col-span-1">
            <Link to="/" className="text-lg font-semibold tracking-tight">
              The Future <span className="text-brand-green">You</span>
            </Link>
            <p className="mt-3 text-sm text-muted-foreground">
              Practice speaking. Read the measurements. Watch the trend line move.
            </p>
            <div className="mt-5 flex gap-2">
              {socialLinks.map((social) => (
                <a
                  key={social.label}
                  href={social.href}
                  target="_blank"
                  rel="noopener noreferrer"
                  aria-label={social.label}
                  className="flex h-9 w-9 items-center justify-center rounded-md border border-border text-muted-foreground transition-colors hover:border-foreground/25 hover:text-foreground"
                >
                  <social.icon className="h-4 w-4" aria-hidden="true" />
                </a>
              ))}
            </div>
          </div>

          {footerLinks.map((group) => (
            <div key={group.heading}>
              <h3 className="mb-3 text-sm font-semibold">{group.heading}</h3>
              <ul className="space-y-2">
                {group.links.map((link) => (
                  <li key={link.href}>
                    <Link
                      to={link.href}
                      className="text-sm text-muted-foreground transition-colors hover:text-foreground"
                    >
                      {link.label}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>

        <div className="mt-10 flex flex-col gap-3 border-t border-border pt-6 text-sm text-muted-foreground sm:flex-row sm:items-center sm:justify-between">
          <p>© {new Date().getFullYear()} The Future You</p>
          <p>Built by one person. Feedback goes straight to the inbox.</p>
        </div>
      </div>
    </footer>
  );
};

export default Footer;
