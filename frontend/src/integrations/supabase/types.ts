export type Json =
  | string
  | number
  | boolean
  | null
  | { [key: string]: Json | undefined }
  | Json[]

export type Database = {
  // Allows to automatically instantiate createClient with right options
  // instead of createClient<Database, { PostgrestVersion: 'XX' }>(URL, KEY)
  __InternalSupabase: {
    PostgrestVersion: "13.0.5"
  }
  public: {
    Tables: {
      events_analytics: {
        Row: {
          created_at: string | null
          event_type: string
          id: string
          payload: Json | null
          session_id: string | null
          user_id: string | null
        }
        Insert: {
          created_at?: string | null
          event_type: string
          id?: string
          payload?: Json | null
          session_id?: string | null
          user_id?: string | null
        }
        Update: {
          created_at?: string | null
          event_type?: string
          id?: string
          payload?: Json | null
          session_id?: string | null
          user_id?: string | null
        }
        Relationships: [
          {
            foreignKeyName: "events_analytics_user_id_fkey"
            columns: ["user_id"]
            isOneToOne: false
            referencedRelation: "profiles"
            referencedColumns: ["id"]
          },
        ]
      }
      feedback: {
        Row: {
          advanced_metrics: Json | null
          clarity_score: number | null
          confidence_score: number | null
          created_at: string | null
          energy_score: number | null
          filler_words_count: number | null
          id: string
          improvements: string[] | null
          key_insights: Json | null
          overall_score: number | null
          pace_score: number | null
          recording_id: string
          strengths: string[] | null
          structure_score: number | null
          stutter_count: number | null
          tone_score: number | null
        }
        Insert: {
          advanced_metrics?: Json | null
          clarity_score?: number | null
          confidence_score?: number | null
          created_at?: string | null
          energy_score?: number | null
          filler_words_count?: number | null
          id?: string
          improvements?: string[] | null
          key_insights?: Json | null
          overall_score?: number | null
          pace_score?: number | null
          recording_id: string
          strengths?: string[] | null
          structure_score?: number | null
          stutter_count?: number | null
          tone_score?: number | null
        }
        Update: {
          advanced_metrics?: Json | null
          clarity_score?: number | null
          confidence_score?: number | null
          created_at?: string | null
          energy_score?: number | null
          filler_words_count?: number | null
          id?: string
          improvements?: string[] | null
          key_insights?: Json | null
          overall_score?: number | null
          pace_score?: number | null
          recording_id?: string
          strengths?: string[] | null
          structure_score?: number | null
          stutter_count?: number | null
          tone_score?: number | null
        }
        Relationships: [
          {
            foreignKeyName: "feedback_recording_id_fkey"
            columns: ["recording_id"]
            isOneToOne: false
            referencedRelation: "recordings"
            referencedColumns: ["id"]
          },
        ]
      }
      profiles: {
        Row: {
          anchors: string[] | null
          avatar_url: string | null
          beta_consent: boolean | null
          bio: string | null
          created_at: string | null
          email: string | null
          full_name: string | null
          goals: string[] | null
          id: string
          onboarding_data: Json | null
          role: string
          updated_at: string | null
        }
        Insert: {
          anchors?: string[] | null
          avatar_url?: string | null
          beta_consent?: boolean | null
          bio?: string | null
          created_at?: string | null
          email?: string | null
          full_name?: string | null
          goals?: string[] | null
          id: string
          onboarding_data?: Json | null
          role?: string
          updated_at?: string | null
        }
        Update: {
          anchors?: string[] | null
          avatar_url?: string | null
          beta_consent?: boolean | null
          bio?: string | null
          created_at?: string | null
          email?: string | null
          full_name?: string | null
          goals?: string[] | null
          id?: string
          onboarding_data?: Json | null
          role?: string
          updated_at?: string | null
        }
        Relationships: []
      }
      play_scores: {
        Row: {
          created_at: string
          display_name: string | null
          id: string
          last_session_id: string | null
          level_id: string
          level_number: number
          score: number
          score_verified: boolean
          stars: number
          updated_at: string
          user_id: string
          xp: number
          xp_verified: boolean
        }
        Insert: {
          created_at?: string
          display_name?: string | null
          id?: string
          last_session_id?: string | null
          level_id: string
          level_number?: number
          score?: number
          score_verified?: boolean
          stars?: number
          updated_at?: string
          user_id: string
          xp?: number
          xp_verified?: boolean
        }
        Update: {
          created_at?: string
          display_name?: string | null
          id?: string
          last_session_id?: string | null
          level_id?: string
          level_number?: number
          score?: number
          score_verified?: boolean
          stars?: number
          updated_at?: string
          user_id?: string
          xp?: number
          xp_verified?: boolean
        }
        Relationships: []
      }
      learn_progress: {
        Row: {
          completed_at: string | null
          current_card_index: number
          done: boolean
          lesson_id: string
          stars: number
          updated_at: string
          user_id: string
          xp: number
        }
        Insert: {
          completed_at?: string | null
          current_card_index?: number
          done?: boolean
          lesson_id: string
          stars?: number
          updated_at?: string
          user_id: string
          xp?: number
        }
        Update: {
          completed_at?: string | null
          current_card_index?: number
          done?: boolean
          lesson_id?: string
          stars?: number
          updated_at?: string
          user_id?: string
          xp?: number
        }
        Relationships: []
      }
      play_level_progress: {
        Row: {
          attempts: number
          best_score: number
          completed_at: string | null
          level_id: string
          stars: number
          status: string
          updated_at: string
          user_id: string
        }
        Insert: {
          attempts?: number
          best_score?: number
          completed_at?: string | null
          level_id: string
          stars?: number
          status?: string
          updated_at?: string
          user_id: string
        }
        Update: {
          attempts?: number
          best_score?: number
          completed_at?: string | null
          level_id?: string
          stars?: number
          status?: string
          updated_at?: string
          user_id?: string
        }
        Relationships: []
      }
      play_score_sessions: {
        Row: {
          created_at: string
          level_id: string
          reward_xp: number
          score: number
          score_verified: boolean
          session_id: string
          user_id: string
          xp_verified: boolean
        }
        Insert: {
          created_at?: string
          level_id: string
          reward_xp?: number
          score: number
          score_verified?: boolean
          session_id: string
          user_id: string
          xp_verified?: boolean
        }
        Update: {
          created_at?: string
          level_id?: string
          reward_xp?: number
          score?: number
          score_verified?: boolean
          session_id?: string
          user_id?: string
          xp_verified?: boolean
        }
        Relationships: []
      }
      play_user_state: {
        Row: {
          badge_dates: Json
          badges: Json
          claimed_sessions: Json
          last_active_date: string | null
          legacy_base_xp: number
          longest_streak: number
          streak: number
          updated_at: string
          user_id: string
          xp: number
          xp_events: Json
        }
        Insert: {
          badge_dates?: Json
          badges?: Json
          claimed_sessions?: Json
          last_active_date?: string | null
          legacy_base_xp?: number
          longest_streak?: number
          streak?: number
          updated_at?: string
          user_id: string
          xp?: number
          xp_events?: Json
        }
        Update: {
          badge_dates?: Json
          badges?: Json
          claimed_sessions?: Json
          last_active_date?: string | null
          legacy_base_xp?: number
          longest_streak?: number
          streak?: number
          updated_at?: string
          user_id?: string
          xp?: number
          xp_events?: Json
        }
        Relationships: []
      }
      server_reward_ledger: {
        Row: {
          created_at: string
          level_id: string
          reward_xp: number
          session_id: string
          source: string
          user_id: string
          verified: boolean
        }
        Insert: {
          created_at?: string
          level_id: string
          reward_xp?: number
          session_id: string
          source?: string
          user_id: string
          verified?: boolean
        }
        Update: {
          created_at?: string
          level_id?: string
          reward_xp?: number
          session_id?: string
          source?: string
          user_id?: string
          verified?: boolean
        }
        Relationships: []
      }
      habits: {
        Row: {
          archived: boolean | null
          category: string | null
          color: string | null
          created_at: string | null
          description: string | null
          frequency: string | null
          icon: string | null
          id: string
          name: string
          target_days: number | null
          updated_at: string | null
          user_id: string
        }
        Insert: {
          archived?: boolean | null
          category?: string | null
          color?: string | null
          created_at?: string | null
          description?: string | null
          frequency?: string | null
          icon?: string | null
          id?: string
          name: string
          target_days?: number | null
          updated_at?: string | null
          user_id: string
        }
        Update: {
          archived?: boolean | null
          category?: string | null
          color?: string | null
          created_at?: string | null
          description?: string | null
          frequency?: string | null
          icon?: string | null
          id?: string
          name?: string
          target_days?: number | null
          updated_at?: string | null
          user_id?: string
        }
        Relationships: [
          {
            foreignKeyName: "habits_user_id_fkey"
            columns: ["user_id"]
            isOneToOne: false
            referencedRelation: "profiles"
            referencedColumns: ["id"]
          }
        ]
      }
      habit_logs: {
        Row: {
          completed: boolean | null
          created_at: string | null
          habit_id: string
          id: string
          logged_date: string
          note: string | null
          user_id: string
        }
        Insert: {
          completed?: boolean | null
          created_at?: string | null
          habit_id: string
          id?: string
          logged_date?: string
          note?: string | null
          user_id: string
        }
        Update: {
          completed?: boolean | null
          created_at?: string | null
          habit_id?: string
          id?: string
          logged_date?: string
          note?: string | null
          user_id?: string
        }
        Relationships: [
          {
            foreignKeyName: "habit_logs_habit_id_fkey"
            columns: ["habit_id"]
            isOneToOne: false
            referencedRelation: "habits"
            referencedColumns: ["id"]
          },
          {
            foreignKeyName: "habit_logs_user_id_fkey"
            columns: ["user_id"]
            isOneToOne: false
            referencedRelation: "profiles"
            referencedColumns: ["id"]
          }
        ]
      }
      companion_messages: {
        Row: {
          content: string
          created_at: string | null
          id: string
          metadata: Json | null
          role: string
          session_id: string | null
          user_id: string
        }
        Insert: {
          content: string
          created_at?: string | null
          id?: string
          metadata?: Json | null
          role: string
          session_id?: string | null
          user_id: string
        }
        Update: {
          content?: string
          created_at?: string | null
          id?: string
          metadata?: Json | null
          role?: string
          session_id?: string | null
          user_id?: string
        }
        Relationships: [
          {
            foreignKeyName: "companion_messages_user_id_fkey"
            columns: ["user_id"]
            isOneToOne: false
            referencedRelation: "profiles"
            referencedColumns: ["id"]
          }
        ]
      }
      reflections_memories: {
        Row: {
          category: string | null
          content: string
          created_at: string | null
          id: string
          tags: string[] | null
          title: string
          user_id: string
        }
        Insert: {
          category?: string | null
          content: string
          created_at?: string | null
          id?: string
          tags?: string[] | null
          title: string
          user_id: string
        }
        Update: {
          category?: string | null
          content?: string
          created_at?: string | null
          id?: string
          tags?: string[] | null
          title?: string
          user_id?: string
        }
        Relationships: [
          {
            foreignKeyName: "reflections_memories_user_id_fkey"
            columns: ["user_id"]
            isOneToOne: false
            referencedRelation: "profiles"
            referencedColumns: ["id"]
          }
        ]
      }
      progress: {
        Row: {
          id: string
          metric_name: string
          metric_value: number
          recorded_at: string | null
          user_id: string
        }
        Insert: {
          id?: string
          metric_name: string
          metric_value: number
          recorded_at?: string | null
          user_id: string
        }
        Update: {
          id?: string
          metric_name?: string
          metric_value?: number
          recorded_at?: string | null
          user_id?: string
        }
        Relationships: []
      }
      promotions: {
        Row: {
          admin_id: string | null
          created_at: string
          id: string
          promoted_to: string
          waitlist_id: string
        }
        Insert: {
          admin_id?: string | null
          created_at?: string
          id?: string
          promoted_to: string
          waitlist_id: string
        }
        Update: {
          admin_id?: string | null
          created_at?: string
          id?: string
          promoted_to?: string
          waitlist_id?: string
        }
        Relationships: [
          {
            foreignKeyName: "promotions_waitlist_id_fkey"
            columns: ["waitlist_id"]
            isOneToOne: false
            referencedRelation: "waitlist_entries"
            referencedColumns: ["id"]
          },
        ]
      }
      prompts: {
        Row: {
          category: string
          created_at: string | null
          id: string
          is_active: boolean | null
          text: string
          updated_at: string | null
        }
        Insert: {
          category: string
          created_at?: string | null
          id?: string
          is_active?: boolean | null
          text: string
          updated_at?: string | null
        }
        Update: {
          category?: string
          created_at?: string | null
          id?: string
          is_active?: boolean | null
          text?: string
          updated_at?: string | null
        }
        Relationships: []
      }
      recordings: {
        Row: {
          created_at: string | null
          description: string | null
          duration_seconds: number | null
          file_size_bytes: number | null
          id: string
          metadata: Json | null
          notified: boolean
          priority: string
          processing_lease_until: string | null
          processing_started_at: string | null
          processing_worker_id: string | null
          result_url: string | null
          source_deleted_at: string | null
          status: string | null
          thumbnail_url: string | null
          title: string | null
          updated_at: string | null
          user_id: string
          video_url: string
        }
        Insert: {
          created_at?: string | null
          description?: string | null
          duration_seconds?: number | null
          file_size_bytes?: number | null
          id?: string
          metadata?: Json | null
          notified?: boolean
          priority?: string
          processing_lease_until?: string | null
          processing_started_at?: string | null
          processing_worker_id?: string | null
          result_url?: string | null
          source_deleted_at?: string | null
          status?: string | null
          thumbnail_url?: string | null
          title?: string | null
          updated_at?: string | null
          user_id: string
          video_url: string
        }
        Update: {
          created_at?: string | null
          description?: string | null
          duration_seconds?: number | null
          file_size_bytes?: number | null
          id?: string
          metadata?: Json | null
          notified?: boolean
          priority?: string
          processing_lease_until?: string | null
          processing_started_at?: string | null
          processing_worker_id?: string | null
          result_url?: string | null
          source_deleted_at?: string | null
          status?: string | null
          thumbnail_url?: string | null
          title?: string | null
          updated_at?: string | null
          user_id?: string
          video_url?: string
        }
        Relationships: []
      }
      transcripts: {
        Row: {
          created_at: string | null
          id: string
          recording_id: string | null
          segments: Json | null
          text: string | null
        }
        Insert: {
          created_at?: string | null
          id?: string
          recording_id?: string | null
          segments?: Json | null
          text?: string | null
        }
        Update: {
          created_at?: string | null
          id?: string
          recording_id?: string | null
          segments?: Json | null
          text?: string | null
        }
        Relationships: [
          {
            foreignKeyName: "transcripts_recording_id_fkey"
            columns: ["recording_id"]
            isOneToOne: false
            referencedRelation: "recordings"
            referencedColumns: ["id"]
          },
        ]
      }
      waitlist_entries: {
        Row: {
          confirm_token: string | null
          created_at: string
          email: string
          id: string
          message: string | null
          name: string | null
          phone: string | null
          referrer: string | null
          role_interest: string
          source: string | null
          status: string
          updated_at: string
        }
        Insert: {
          confirm_token?: string | null
          created_at?: string
          email: string
          id?: string
          message?: string | null
          name?: string | null
          phone?: string | null
          referrer?: string | null
          role_interest: string
          source?: string | null
          status?: string
          updated_at?: string
        }
        Update: {
          confirm_token?: string | null
          created_at?: string
          email?: string
          id?: string
          message?: string | null
          name?: string | null
          phone?: string | null
          referrer?: string | null
          role_interest?: string
          source?: string | null
          status?: string
          updated_at?: string
        }
        Relationships: []
      }
    }
    Views: {
      [_ in never]: never
    }
    Functions: {
      current_user_id: { Args: never; Returns: string }
      get_current_user_id: { Args: never; Returns: string }
      send_pending_notifications: {
        Args: never
        Returns: {
          recording_id: string
          status: string
          user_email: string
        }[]
      }
      submit_play_score: {
        Args: {
          p_base_reward: number
          p_display_name?: string | null
          p_level_id: string
          p_level_number: number
          p_score: number
          p_score_mult: number
          p_session_id: string
          p_star_mult: number
          p_stars: number
          p_unlock_threshold: number
          p_user_id: string
        }
        Returns: {
          already_claimed: boolean
          display_name: string | null
          recorded_at: string
          reward_xp: number
          score: number
          score_verified: boolean
          stars: number
          xp: number
          xp_verified: boolean
        }[]
      }
    }
    Enums: {
      [_ in never]: never
    }
    CompositeTypes: {
      [_ in never]: never
    }
  }
}

type DatabaseWithoutInternals = Omit<Database, "__InternalSupabase">

type DefaultSchema = DatabaseWithoutInternals[Extract<keyof Database, "public">]

export type Tables<
  DefaultSchemaTableNameOrOptions extends
    | keyof (DefaultSchema["Tables"] & DefaultSchema["Views"])
    | { schema: keyof DatabaseWithoutInternals },
  TableName extends DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof (DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"] &
        DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Views"])
    : never = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? (DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"] &
      DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Views"])[TableName] extends {
      Row: infer R
    }
    ? R
    : never
  : DefaultSchemaTableNameOrOptions extends keyof (DefaultSchema["Tables"] &
        DefaultSchema["Views"])
    ? (DefaultSchema["Tables"] &
        DefaultSchema["Views"])[DefaultSchemaTableNameOrOptions] extends {
        Row: infer R
      }
      ? R
      : never
    : never

export type TablesInsert<
  DefaultSchemaTableNameOrOptions extends
    | keyof DefaultSchema["Tables"]
    | { schema: keyof DatabaseWithoutInternals },
  TableName extends DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"]
    : never = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"][TableName] extends {
      Insert: infer I
    }
    ? I
    : never
  : DefaultSchemaTableNameOrOptions extends keyof DefaultSchema["Tables"]
    ? DefaultSchema["Tables"][DefaultSchemaTableNameOrOptions] extends {
        Insert: infer I
      }
      ? I
      : never
    : never

export type TablesUpdate<
  DefaultSchemaTableNameOrOptions extends
    | keyof DefaultSchema["Tables"]
    | { schema: keyof DatabaseWithoutInternals },
  TableName extends DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"]
    : never = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"][TableName] extends {
      Update: infer U
    }
    ? U
    : never
  : DefaultSchemaTableNameOrOptions extends keyof DefaultSchema["Tables"]
    ? DefaultSchema["Tables"][DefaultSchemaTableNameOrOptions] extends {
        Update: infer U
      }
      ? U
      : never
    : never

export type Enums<
  DefaultSchemaEnumNameOrOptions extends
    | keyof DefaultSchema["Enums"]
    | { schema: keyof DatabaseWithoutInternals },
  EnumName extends DefaultSchemaEnumNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaEnumNameOrOptions["schema"]]["Enums"]
    : never = never,
> = DefaultSchemaEnumNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[DefaultSchemaEnumNameOrOptions["schema"]]["Enums"][EnumName]
  : DefaultSchemaEnumNameOrOptions extends keyof DefaultSchema["Enums"]
    ? DefaultSchema["Enums"][DefaultSchemaEnumNameOrOptions]
    : never

export type CompositeTypes<
  PublicCompositeTypeNameOrOptions extends
    | keyof DefaultSchema["CompositeTypes"]
    | { schema: keyof DatabaseWithoutInternals },
  CompositeTypeName extends PublicCompositeTypeNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals
  }
    ? keyof DatabaseWithoutInternals[PublicCompositeTypeNameOrOptions["schema"]]["CompositeTypes"]
    : never = never,
> = PublicCompositeTypeNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals
}
  ? DatabaseWithoutInternals[PublicCompositeTypeNameOrOptions["schema"]]["CompositeTypes"][CompositeTypeName]
  : PublicCompositeTypeNameOrOptions extends keyof DefaultSchema["CompositeTypes"]
    ? DefaultSchema["CompositeTypes"][PublicCompositeTypeNameOrOptions]
    : never

export const Constants = {
  public: {
    Enums: {},
  },
} as const
