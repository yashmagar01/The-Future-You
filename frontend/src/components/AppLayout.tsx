import { ReactNode } from 'react';
import Layout from './Layout';

interface AppLayoutProps {
  children: ReactNode;
}

/**
 * The app pages used to have their own fixed sidebar shell. It duplicated the
 * main navigation and broke below 1024px, so they now share the single Layout.
 */
export function AppLayout({ children }: AppLayoutProps) {
  return (
    <Layout>
      <div className="px-4 py-6 sm:px-6 lg:px-8">{children}</div>
    </Layout>
  );
}
