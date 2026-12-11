import React, { Component, ErrorInfo, ReactNode } from 'react';
import { AlertCircle, RefreshCw, ExternalLink } from 'lucide-react';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  error: Error | null;
}

export class ErrorBoundary extends Component<Props, State> {
  public state: State = {
    hasError: false,
    error: null,
  };

  public static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error };
  }

  public componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('Uncaught error:', error, errorInfo);
  }

  private handleReload = () => {
    window.location.reload();
  };

  private isSupabaseConfigError = () => {
    const errorMessage = this.state.error?.message || '';
    return (
      errorMessage.includes('Invalid supabaseUrl') ||
      errorMessage.includes('supabase') ||
      errorMessage.includes('VITE_SUPABASE')
    );
  };

  public render() {
    if (this.state.hasError) {
      const isConfigError = this.isSupabaseConfigError();

      return (
        <div className="min-h-screen bg-background flex items-center justify-center p-4">
          <div className="max-w-2xl w-full bg-card rounded-lg border border-border p-8">
            <div className="flex items-start gap-4 mb-6">
              <div className="flex-shrink-0">
                <AlertCircle className="w-12 h-12 text-destructive" />
              </div>
              <div className="flex-1">
                <h1 className="text-2xl font-bold text-foreground mb-2">
                  {isConfigError ? 'Setup Required' : 'Something Went Wrong'}
                </h1>
                <p className="text-muted-foreground mb-4">
                  {isConfigError
                    ? "Your Supabase project isn't configured yet. Let's fix that!"
                    : 'An unexpected error occurred. Please try refreshing the page.'}
                </p>
              </div>
            </div>

            {isConfigError && (
              <div className="bg-secondary border border-border rounded-lg p-6 mb-6">
                <h2 className="text-lg font-semibold text-foreground mb-3">
                  Quick Setup
                </h2>
                <ol className="space-y-3 text-sm text-muted-foreground">
                  <li className="flex items-start gap-2">
                    <span className="flex-shrink-0 font-bold">1.</span>
                    <div>
                      <span className="font-medium">Create Supabase Project:</span>
                      <br />
                      <a
                        href="https://supabase.com"
                        target="_blank"
                        rel="noopener noreferrer"
                        className="text-primary hover:underline inline-flex items-center gap-1"
                      >
                        Visit supabase.com <ExternalLink className="w-3 h-3" />
                      </a>
                    </div>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="flex-shrink-0 font-bold">2.</span>
                    <div>
                      <span className="font-medium">Get your credentials:</span>
                      <br />
                      Dashboard - Settings - API - Copy URL and Key
                    </div>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="flex-shrink-0 font-bold">3.</span>
                    <div>
                      <span className="font-medium">Update .env file:</span>
                      <br />
                      Replace placeholder values with your real credentials
                    </div>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="flex-shrink-0 font-bold">4.</span>
                    <div>
                      <span className="font-medium">Apply database migrations:</span>
                      <br />
                      Run SQL files in supabase/migrations/ folder
                    </div>
                  </li>
                  <li className="flex items-start gap-2">
                    <span className="flex-shrink-0 font-bold">5.</span>
                    <div>
                      <span className="font-medium">Restart dev server:</span>
                      <br />
                      Press Ctrl+C and run <code className="bg-secondary px-1 rounded">npm run dev</code>
                    </div>
                  </li>
                </ol>
                <div className="mt-4 pt-4 border-t border-border">
                  <p className="text-sm text-muted-foreground">
                    <span className="font-medium">Need detailed instructions?</span>
                    <br />
                    Check <code className="bg-secondary px-1 rounded">SETUP_SUPABASE_PROJECT.md</code> in your project folder
                  </p>
                </div>
              </div>
            )}

            {!isConfigError && (
              <div className="bg-secondary border border-border rounded-lg p-4 mb-6">
                <h3 className="font-medium text-foreground mb-2">Error Details:</h3>
                <pre className="text-xs text-muted-foreground overflow-auto p-3 bg-card rounded border border-border">
                  {this.state.error?.message || 'Unknown error'}
                </pre>
              </div>
            )}

            <div className="flex gap-3">
              <button
                onClick={this.handleReload}
                className="flex-1 flex items-center justify-center gap-2 bg-primary text-primary-foreground font-medium py-3 px-6 rounded-lg hover:bg-primary/90 transition-colors shadow-sm"
              >
                <RefreshCw className="w-5 h-5" />
                Reload Page
              </button>
              {isConfigError && (
                <a
                  href="https://supabase.com"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="flex-1 flex items-center justify-center gap-2 bg-card text-foreground font-medium py-3 px-6 rounded-lg border-2 border-border hover:border-foreground/25 transition-colors"
                >
                  <ExternalLink className="w-5 h-5" />
                  Open Supabase
                </a>
              )}
            </div>

            <div className="mt-6 pt-6 border-t border-border text-center">
              <p className="text-sm text-muted-foreground">
                Check the browser console (F12) for more details
              </p>
            </div>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
