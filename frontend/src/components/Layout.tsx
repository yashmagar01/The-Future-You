import { ReactNode, useState, useEffect } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { LogOut, Home, Video, Image as ImageIcon, TrendingUp, Menu, X, User, Settings, Gamepad2, BookOpen, Flame, MessageCircle } from "lucide-react";
import { cn } from "@/lib/utils";
import { useAuth } from "@/contexts/AuthContext";
import { usePlay } from "@/contexts/PlayContext";
import { Button } from "@/components/ui/button";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import {
  Sheet,
  SheetContent,
  SheetTrigger,
  SheetClose,
} from "@/components/ui/sheet";
import { useToast } from "@/hooks/use-toast";
import Footer from "@/components/home/Footer";
import { LucideIcon } from "lucide-react";

interface LayoutProps {
  children: ReactNode;
}

const navLinks = [
  { name: "Home", path: "/", icon: Home },
  { name: "Record", path: "/record", icon: Video },
  { name: "Gallery", path: "/gallery", icon: ImageIcon },
  { name: "Dashboard", path: "/dashboard", icon: TrendingUp },
  { name: "Learn", path: "/learn", icon: BookOpen },
  { name: "Play", path: "/play", icon: Gamepad2 },
];

const userLinks = [
  { name: "Companion", path: "/companion", icon: MessageCircle },
  { name: "Profile", path: "/profile", icon: User },
  { name: "Settings", path: "/settings", icon: Settings },
];

const Wordmark = ({ className }: { className?: string }) => (
  <span className={cn("inline-flex items-center gap-2 font-semibold tracking-tight", className)}>
    <img src="/brand-mark.png" alt="" className="h-7 w-auto shrink-0 object-contain" aria-hidden="true" />
    <span>
      The Future <span className="text-brand-green">You</span>
    </span>
  </span>
);

const NavLink = ({ to, icon: Icon, label, onClick }: { to: string; icon: LucideIcon; label: string; onClick?: () => void }) => {
  const location = useLocation();
  const isActive = location.pathname === to;

  return (
    <Link
      to={to}
      onClick={onClick}
      aria-current={isActive ? "page" : undefined}
      className={cn(
        "flex items-center gap-2 rounded-md px-3 py-2 text-sm transition-colors",
        isActive
          ? "bg-primary/10 font-semibold text-primary"
          : "font-medium text-muted-foreground hover:bg-muted hover:text-foreground"
      )}
    >
      <Icon className="h-4 w-4" aria-hidden="true" />
      <span>{label}</span>
    </Link>
  );
};

const Layout = ({ children }: LayoutProps) => {
  const location = useLocation();
  const navigate = useNavigate();
  const { user, signOut } = useAuth();
  const { streak, playerLevel, xp } = usePlay();
  const { toast } = useToast();
  const [isScrolled, setIsScrolled] = useState(false);

  useEffect(() => {
    const handleScroll = () => {
      setIsScrolled(window.scrollY > 10);
    };
    
    window.addEventListener('scroll', handleScroll);
    return () => window.removeEventListener('scroll', handleScroll);
  }, []);

  const handleSignOut = async () => {
    await signOut();
    toast({
      title: "Signed out successfully",
      description: "Come back soon!",
    });
    navigate("/login");
  };
  
  return (
    <div className="min-h-screen flex flex-col bg-background">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-[60] focus:rounded-md focus:bg-card focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:shadow-medium"
      >
        Skip to content
      </a>
      <nav
        aria-label="Main navigation"
        className={cn(
          "sticky top-0 z-50 px-4 py-3 transition-colors duration-150",
          "border-b bg-background",
          isScrolled ? "border-border shadow-soft" : "border-transparent"
        )}
      >
        <div className="container mx-auto max-w-7xl flex items-center justify-between gap-4">
          {/* Logo */}
          <div className="flex-shrink-0">
            <Link to="/" className="flex items-center gap-2" aria-label="The Future You, home">
              <Wordmark className="text-lg text-foreground" />
            </Link>
          </div>
          
          {/* Desktop Nav Links - Centered */}
          <div className="hidden lg:flex items-center justify-center flex-1 px-6">
            <div className="flex items-center gap-1">
              {navLinks.map((link) => (
                <NavLink
                  key={link.path}
                  to={link.path}
                  icon={link.icon}
                  label={link.name}
                />
              ))}
            </div>
          </div>
          
          {/* Right Side Actions */}
          <div className="flex items-center gap-2 flex-shrink-0">
            {!user && (
              <Button
                size="sm"
                asChild
                className="hidden lg:inline-flex h-10 px-5 font-medium"
              >
                <Link to="/waitlist">Join waitlist</Link>
              </Button>
            )}

            {/* Streak and level, linked to the page that explains them */}
            <Link
              to="/play"
              className="hidden sm:inline-flex items-center gap-1.5 rounded-md border border-border bg-card px-3 py-1.5 text-xs font-semibold text-foreground transition-colors hover:bg-muted"
              title={`Level ${playerLevel.level}: ${playerLevel.currentRank.title}, ${xp} XP`}
            >
              <span aria-hidden="true">{playerLevel.currentRank.emoji}</span>
              <span>Lv. {playerLevel.level}</span>
              <span className="flex items-center gap-0.5 text-warning">
                <Flame className="h-3.5 w-3.5" aria-hidden="true" />
                {streak}d
              </span>
            </Link>
            
            {user ? (
              <DropdownMenu>
                <DropdownMenuTrigger asChild>
                  <button
                    className="flex items-center justify-center h-11 w-11 rounded-md focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2"
                    aria-label="Open account menu"
                  >
                    <Avatar className="h-9 w-9 border border-border">
                      <AvatarImage src={user?.user_metadata?.avatar_url} alt="" />
                      <AvatarFallback className="bg-primary text-primary-foreground text-xs font-bold">
                        {user?.email?.charAt(0).toUpperCase() || 'U'}
                      </AvatarFallback>
                    </Avatar>
                  </button>
                </DropdownMenuTrigger>
                
                <DropdownMenuContent align="end" className="w-56 p-2">
                  <DropdownMenuLabel className="px-2 py-1.5">
                    <div className="flex flex-col space-y-1">
                      <p className="text-sm font-medium leading-none text-foreground">
                        {user?.user_metadata?.full_name || 'Your account'}
                      </p>
                      <p className="text-xs text-muted-foreground leading-none">
                        {user?.email}
                      </p>
                    </div>
                  </DropdownMenuLabel>
                  
                  <DropdownMenuSeparator />
                  
                  {userLinks.map((link) => (
                    <DropdownMenuItem key={link.path} asChild className="rounded-md">
                      <Link to={link.path} className="flex items-center">
                        <link.icon className="mr-2 h-4 w-4" aria-hidden="true" />
                        {link.name}
                      </Link>
                    </DropdownMenuItem>
                  ))}
                  
                  <DropdownMenuSeparator />
                  
                  <DropdownMenuItem 
                    onClick={handleSignOut} 
                    className="rounded-md text-destructive focus:bg-destructive/10 focus:text-destructive"
                  >
                    <LogOut className="mr-2 h-4 w-4" aria-hidden="true" />
                    Sign out
                  </DropdownMenuItem>
                </DropdownMenuContent>
              </DropdownMenu>
            ) : (
              <Button
                variant="ghost"
                size="sm"
                asChild
                className="h-10 px-4 font-medium"
              >
                <Link to="/login">Sign in</Link>
              </Button>
            )}

            {/* Mobile and tablet menu trigger */}
            <div className="lg:hidden">
              <Sheet>
                <SheetTrigger asChild>
                  <Button 
                    variant="ghost" 
                    size="icon" 
                    className="h-11 w-11"
                    aria-label="Open navigation menu"
                  >
                    <Menu className="h-6 w-6" aria-hidden="true" />
                  </Button>
                </SheetTrigger>
                <SheetContent 
                  side="top" 
                  className="w-full border-b p-0 rounded-b-xl lg:hidden"
                >
                  <div className="flex flex-col max-h-[85vh] overflow-y-auto">
                    <div className="flex items-center justify-between px-5 py-4 border-b border-border">
                      <Wordmark className="text-lg" />
                      <SheetClose asChild>
                        <Button variant="ghost" size="icon" aria-label="Close menu" className="h-10 w-10">
                          <X className="h-5 w-5" aria-hidden="true" />
                        </Button>
                      </SheetClose>
                    </div>

                    <nav aria-label="Mobile navigation" className="flex flex-col px-3 py-4 gap-1">
                      {[...navLinks, ...(user ? userLinks : [])].map((link) => {
                        const isActive = location.pathname === link.path;
                        return (
                          <SheetClose key={link.path} asChild>
                            <Link
                              to={link.path}
                              aria-current={isActive ? "page" : undefined}
                              className={cn(
                                "flex items-center gap-3 rounded-md px-4 py-3 text-base transition-colors",
                                isActive
                                  ? "bg-primary/10 font-semibold text-primary"
                                  : "font-medium text-muted-foreground hover:bg-muted hover:text-foreground"
                              )}
                            >
                              <link.icon className="h-5 w-5" aria-hidden="true" />
                              {link.name}
                            </Link>
                          </SheetClose>
                        );
                      })}
                    </nav>

                    <div className="mt-auto border-t border-border p-4">
                      {!user ? (
                        <div className="flex flex-col gap-3">
                          <SheetClose asChild>
                            <Button asChild className="w-full h-12 text-base font-medium">
                              <Link to="/login">Sign in</Link>
                            </Button>
                          </SheetClose>
                          <SheetClose asChild>
                            <Button asChild variant="outline" className="w-full h-12 text-base font-medium">
                              <Link to="/waitlist">Join waitlist</Link>
                            </Button>
                          </SheetClose>
                        </div>
                      ) : (
                        <div className="flex items-center gap-3 rounded-lg border border-border p-3">
                          <Avatar className="h-10 w-10 border border-border">
                            <AvatarImage src={user?.user_metadata?.avatar_url} alt="" />
                            <AvatarFallback className="bg-primary text-primary-foreground font-bold">
                              {user?.email?.charAt(0).toUpperCase()}
                            </AvatarFallback>
                          </Avatar>
                          <div className="flex-1 min-w-0">
                            <p className="text-sm font-semibold text-foreground truncate leading-tight">
                              {user?.user_metadata?.full_name || 'Your account'}
                            </p>
                            <p className="text-xs text-muted-foreground truncate leading-tight mt-0.5">
                              {user?.email}
                            </p>
                          </div>
                          <Button
                            variant="ghost"
                            size="icon"
                            onClick={handleSignOut}
                            aria-label="Sign out"
                            className="h-10 w-10 text-muted-foreground hover:text-destructive"
                          >
                            <LogOut className="h-4 w-4" aria-hidden="true" />
                          </Button>
                        </div>
                      )}
                    </div>
                  </div>
                </SheetContent>
              </Sheet>
            </div>
          </div>
        </div>
      </nav>
      
      <main id="main-content" className="flex-1">
        {children}
      </main>
      
      <Footer />
    </div>
  );
};

export default Layout;
