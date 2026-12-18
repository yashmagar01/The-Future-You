import { createClient } from '@supabase/supabase-js';

const supabaseUrl = import.meta.env.VITE_SUPABASE_URL;
const supabaseAnonKey = import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY;
export const supabase = createClient(supabaseUrl, supabaseAnonKey);
const localProcessorUrl = (import.meta.env.VITE_LOCAL_PROCESSOR_URL as string) || 'http://localhost:3001';

async function getAuthHeader() {
    const { data: { session } } = await supabase.auth.getSession();
    if (!session) throw new Error("No active session");
    return {
        'Authorization': `Bearer ${session.access_token}`,
        'Content-Type': 'application/json',
    };
}

export const api = {
    onboard: async (data: Record<string, unknown>) => {
        const headers = await getAuthHeader();
        const response = await fetch(`${supabaseUrl}/functions/v1/onboard`, {
            method: 'POST',
            headers,
            body: JSON.stringify(data),
        });
        if (!response.ok) throw new Error('Onboarding failed');
        return response.json();
    },

    getProfile: async (userId?: string) => {
        const headers = await getAuthHeader();
        const url = new URL(`${supabaseUrl}/functions/v1/onboard`);
        if (userId) url.searchParams.append('userId', userId);

        const response = await fetch(url.toString(), {
            method: 'GET',
            headers,
        });
        if (!response.ok) throw new Error('Failed to fetch profile');
        return response.json();
    },

    generatePrompt: async () => {
        const headers = await getAuthHeader();
        const response = await fetch(`${supabaseUrl}/functions/v1/generate-prompt`, {
            method: 'GET',
            headers,
        });
        if (!response.ok) throw new Error('Failed to generate prompt');
        return response.json();
    },

    prepareRecording: async (file: File, title?: string) => {
        const headers = await getAuthHeader();
        const response = await fetch(`${supabaseUrl}/functions/v1/record-prepare`, {
            method: 'POST',
            headers,
            body: JSON.stringify({
                filename: file.name,
                fileType: file.type,
                fileSize: file.size,
                title,
            }),
        });
        if (!response.ok) throw new Error('Failed to prepare recording');
        return response.json();
    },

    completeRecording: async (recordingId: string) => {
        const headers = await getAuthHeader();
        const response = await fetch(`${supabaseUrl}/functions/v1/record-complete`, {
            method: 'POST',
            headers,
            body: JSON.stringify({ recordingId }),
        });
        if (!response.ok) throw new Error('Failed to complete recording');
        return response.json();
    },

    uploadVideo: async (uploadUrl: string, file: File) => {
        const response = await fetch(uploadUrl, {
            method: 'PUT',
            body: file,
            headers: {
                'Content-Type': file.type,
            },
        });
        if (!response.ok) throw new Error('Upload failed');
        return response;
    },

    savePlayScore: async (data: {
        userId: string;
        levelId: string;
        score: number;
        stars?: number;
        xp?: number;
        sessionId?: string;
        displayName?: string;
    }) => {
        const headers = await getAuthHeader();
        const response = await fetch(`${localProcessorUrl}/api/play/score`, {
            method: 'POST',
            headers,
            body: JSON.stringify(data),
        });
        if (!response.ok) throw new Error('Failed to save play score');
        return response.json();
    },

    fetchPlayRewardsSummary: async () => {
        const headers = await getAuthHeader();
        const response = await fetch(`${localProcessorUrl}/api/play/rewards/summary`, { headers });
        if (response.status === 503) {
            return { status: 'unavailable' as const, summary: null };
        }
        if (!response.ok) {
            throw new Error(`Failed to fetch reward summary (${response.status})`);
        }
        const data = (await response.json()) as {
            userId: string;
            serverDerivedXp: number;
            verifiedXp: number;
            entriesCount: number;
            clientStateAuthoritative: boolean;
            trustModel: string;
        };
        return { status: 'loaded' as const, summary: data };
    },

    fetchLeaderboard: async (levelId: string) => {
        const headers = await getAuthHeader();
        const response = await fetch(`${localProcessorUrl}/api/leaderboard/${levelId}`, { headers });
        if (!response.ok) throw new Error('Failed to fetch leaderboard');
        const data = await response.json();
        return (data.entries ?? []) as Array<{
            user_id: string;
            name?: string;
            score: number;
            stars: number;
            xp: number;
            score_verified?: boolean;
            xp_verified?: boolean;
            xp_source?: string;
            recorded_at?: string;
            demo?: boolean;
        }>;
    },
};
