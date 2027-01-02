export type Json =
  | string
  | number
  | boolean
  | null
  | { [key: string]: Json | undefined }
  | Json[];

export type Database = {
  graphql_public: {
    Tables: {
      [_ in never]: never;
    };
    Views: {
      [_ in never]: never;
    };
    Functions: {
      graphql: {
        Args: {
          extensions?: Json;
          operationName?: string;
          query?: string;
          variables?: Json;
        };
        Returns: Json;
      };
    };
    Enums: {
      [_ in never]: never;
    };
    CompositeTypes: {
      [_ in never]: never;
    };
  };
  public: {
    Tables: {
      api_keys: {
        Row: {
          created_at: string;
          id: string;
          key_hash: string;
          last_used_at: string | null;
          name: string;
          prefix: string;
          revoked_at: string | null;
          scopes: string[];
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          id?: string;
          key_hash: string;
          last_used_at?: string | null;
          name: string;
          prefix: string;
          revoked_at?: string | null;
          scopes?: string[];
          user_id: string;
        };
        Update: {
          created_at?: string;
          id?: string;
          key_hash?: string;
          last_used_at?: string | null;
          name?: string;
          prefix?: string;
          revoked_at?: string | null;
          scopes?: string[];
          user_id?: string;
        };
        Relationships: [];
      };
      app_admins: {
        Row: {
          created_at: string;
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          user_id: string;
        };
        Update: {
          created_at?: string;
          user_id?: string;
        };
        Relationships: [];
      };
      changelog_entries: {
        Row: {
          created_at: string;
          description: string;
          id: string;
          image_url: string | null;
          published_on: string;
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          description: string;
          id?: string;
          image_url?: string | null;
          published_on?: string;
          updated_at?: string;
        };
        Update: {
          created_at?: string;
          description?: string;
          id?: string;
          image_url?: string | null;
          published_on?: string;
          updated_at?: string;
        };
        Relationships: [];
      };
      content_reports: {
        Row: {
          action: Database["public"]["Enums"]["report_action"] | null;
          created_at: string;
          details: string | null;
          id: string;
          map_id: string | null;
          reason: Database["public"]["Enums"]["report_reason"];
          reporter_user_id: string | null;
          resolved_at: string | null;
          resolved_by_user_id: string | null;
          snapshot: NonNullable<Json>;
          status: Database["public"]["Enums"]["report_status"];
          target_id: string;
          target_type: Database["public"]["Enums"]["report_target"];
          target_user_id: string | null;
        };
        ComputedFields: never;
        Insert: {
          action?: Database["public"]["Enums"]["report_action"] | null;
          created_at?: string;
          details?: string | null;
          id?: string;
          map_id?: string | null;
          reason: Database["public"]["Enums"]["report_reason"];
          reporter_user_id?: string | null;
          resolved_at?: string | null;
          resolved_by_user_id?: string | null;
          snapshot?: NonNullable<Json>;
          status?: Database["public"]["Enums"]["report_status"];
          target_id: string;
          target_type: Database["public"]["Enums"]["report_target"];
          target_user_id?: string | null;
        };
        Update: {
          action?: Database["public"]["Enums"]["report_action"] | null;
          created_at?: string;
          details?: string | null;
          id?: string;
          map_id?: string | null;
          reason?: Database["public"]["Enums"]["report_reason"];
          reporter_user_id?: string | null;
          resolved_at?: string | null;
          resolved_by_user_id?: string | null;
          snapshot?: NonNullable<Json>;
          status?: Database["public"]["Enums"]["report_status"];
          target_id?: string;
          target_type?: Database["public"]["Enums"]["report_target"];
          target_user_id?: string | null;
        };
        Relationships: [];
      };
      map_invitations: {
        Row: {
          created_at: string;
          expires_at: string;
          id: string;
          invited_by_user_id: string;
          invited_role: Database["public"]["Enums"]["map_member_role"];
          invitee_email: string;
          map_id: string;
          status: Database["public"]["Enums"]["map_invitation_status"];
          token: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          expires_at?: string;
          id?: string;
          invited_by_user_id: string;
          invited_role: Database["public"]["Enums"]["map_member_role"];
          invitee_email: string;
          map_id: string;
          status?: Database["public"]["Enums"]["map_invitation_status"];
          token?: string;
        };
        Update: {
          created_at?: string;
          expires_at?: string;
          id?: string;
          invited_by_user_id?: string;
          invited_role?: Database["public"]["Enums"]["map_member_role"];
          invitee_email?: string;
          map_id?: string;
          status?: Database["public"]["Enums"]["map_invitation_status"];
          token?: string;
        };
        Relationships: [
          {
            foreignKeyName: "map_invitations_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      map_members: {
        Row: {
          created_at: string;
          map_id: string;
          role: Database["public"]["Enums"]["map_member_role"];
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          map_id: string;
          role?: Database["public"]["Enums"]["map_member_role"];
          user_id: string;
        };
        Update: {
          created_at?: string;
          map_id?: string;
          role?: Database["public"]["Enums"]["map_member_role"];
          user_id?: string;
        };
        Relationships: [
          {
            foreignKeyName: "map_members_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      map_plugins: {
        Row: {
          config: NonNullable<Json>;
          created_at: string;
          enabled: boolean;
          id: string;
          map_id: string;
          plugin_type_id: string;
          status: Database["public"]["Enums"]["plugin_link_status"];
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          config?: NonNullable<Json>;
          created_at?: string;
          enabled?: boolean;
          id?: string;
          map_id: string;
          plugin_type_id: string;
          status?: Database["public"]["Enums"]["plugin_link_status"];
          updated_at?: string;
        };
        Update: {
          config?: NonNullable<Json>;
          created_at?: string;
          enabled?: boolean;
          id?: string;
          map_id?: string;
          plugin_type_id?: string;
          status?: Database["public"]["Enums"]["plugin_link_status"];
          updated_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "map_connectors_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      map_slug_redirects: {
        Row: {
          created_at: string;
          map_id: string;
          owner_id: string;
          slug: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          map_id: string;
          owner_id: string;
          slug: string;
        };
        Update: {
          created_at?: string;
          map_id?: string;
          owner_id?: string;
          slug?: string;
        };
        Relationships: [
          {
            foreignKeyName: "map_slug_redirects_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      map_visits: {
        Row: {
          map_id: string;
          user_id: string;
          visited_at: string;
        };
        ComputedFields: never;
        Insert: {
          map_id: string;
          user_id: string;
          visited_at?: string;
        };
        Update: {
          map_id?: string;
          user_id?: string;
          visited_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "map_visits_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      maps: {
        Row: {
          cover_photo_id: string | null;
          cover_url: string | null;
          created_at: string;
          created_by_user_id: string;
          default_map_view: Database["public"]["Enums"]["map_view_segment"];
          description: string | null;
          enabled_map_views: NonNullable<Json>;
          hidden_at: string | null;
          icon_emoji: string | null;
          id: string;
          name: string;
          show_on_profile: boolean;
          show_pin_route: boolean;
          show_plugin_outputs: NonNullable<Json>;
          slug: string;
          style: Database["public"]["Enums"]["map_style"];
          style_hillshades: boolean;
          style_satellite_labels: boolean;
          updated_at: string;
          visibility: Database["public"]["Enums"]["visibility"];
        };
        ComputedFields: never;
        Insert: {
          cover_photo_id?: string | null;
          cover_url?: string | null;
          created_at?: string;
          created_by_user_id: string;
          default_map_view?: Database["public"]["Enums"]["map_view_segment"];
          description?: string | null;
          enabled_map_views?: NonNullable<Json>;
          hidden_at?: string | null;
          icon_emoji?: string | null;
          id?: string;
          name: string;
          show_on_profile?: boolean;
          show_pin_route?: boolean;
          show_plugin_outputs?: NonNullable<Json>;
          slug?: string;
          style?: Database["public"]["Enums"]["map_style"];
          style_hillshades?: boolean;
          style_satellite_labels?: boolean;
          updated_at?: string;
          visibility?: Database["public"]["Enums"]["visibility"];
        };
        Update: {
          cover_photo_id?: string | null;
          cover_url?: string | null;
          created_at?: string;
          created_by_user_id?: string;
          default_map_view?: Database["public"]["Enums"]["map_view_segment"];
          description?: string | null;
          enabled_map_views?: NonNullable<Json>;
          hidden_at?: string | null;
          icon_emoji?: string | null;
          id?: string;
          name?: string;
          show_on_profile?: boolean;
          show_pin_route?: boolean;
          show_plugin_outputs?: NonNullable<Json>;
          slug?: string;
          style?: Database["public"]["Enums"]["map_style"];
          style_hillshades?: boolean;
          style_satellite_labels?: boolean;
          updated_at?: string;
          visibility?: Database["public"]["Enums"]["visibility"];
        };
        Relationships: [
          {
            foreignKeyName: "maps_cover_photo_id_fkey";
            columns: ["cover_photo_id"];
            isOneToOne: false;
            referencedRelation: "photos";
            referencedColumns: ["id"];
          },
        ];
      };
      notifications: {
        Row: {
          action_path: string | null;
          body: string | null;
          created_at: string;
          id: string;
          payload: NonNullable<Json>;
          read_at: string | null;
          title: string;
          type: Database["public"]["Enums"]["notification_type"];
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          action_path?: string | null;
          body?: string | null;
          created_at?: string;
          id?: string;
          payload?: NonNullable<Json>;
          read_at?: string | null;
          title: string;
          type: Database["public"]["Enums"]["notification_type"];
          user_id: string;
        };
        Update: {
          action_path?: string | null;
          body?: string | null;
          created_at?: string;
          id?: string;
          payload?: NonNullable<Json>;
          read_at?: string | null;
          title?: string;
          type?: Database["public"]["Enums"]["notification_type"];
          user_id?: string;
        };
        Relationships: [];
      };
      photos: {
        Row: {
          captured_at: string | null;
          created_at: string;
          external_ref: Json | null;
          height: number | null;
          id: string;
          is_cover: boolean;
          map_id: string;
          pin_id: string;
          sort_order: number;
          source_plugin_id: string | null;
          storage_path: string | null;
          width: number | null;
        };
        ComputedFields: never;
        Insert: {
          captured_at?: string | null;
          created_at?: string;
          external_ref?: Json | null;
          height?: number | null;
          id?: string;
          is_cover?: boolean;
          map_id: string;
          pin_id: string;
          sort_order?: number;
          source_plugin_id?: string | null;
          storage_path?: string | null;
          width?: number | null;
        };
        Update: {
          captured_at?: string | null;
          created_at?: string;
          external_ref?: Json | null;
          height?: number | null;
          id?: string;
          is_cover?: boolean;
          map_id?: string;
          pin_id?: string;
          sort_order?: number;
          source_plugin_id?: string | null;
          storage_path?: string | null;
          width?: number | null;
        };
        Relationships: [
          {
            foreignKeyName: "photos_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "photos_pin_id_fkey";
            columns: ["pin_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
        ];
      };
      pin_comments: {
        Row: {
          author_display_name: string;
          author_guest_id: string | null;
          author_user_id: string | null;
          body: string;
          created_at: string;
          id: string;
          map_id: string;
          pin_id: string;
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          author_display_name: string;
          author_guest_id?: string | null;
          author_user_id?: string | null;
          body: string;
          created_at?: string;
          id?: string;
          map_id: string;
          pin_id: string;
          updated_at?: string;
        };
        Update: {
          author_display_name?: string;
          author_guest_id?: string | null;
          author_user_id?: string | null;
          body?: string;
          created_at?: string;
          id?: string;
          map_id?: string;
          pin_id?: string;
          updated_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "pin_comments_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pin_comments_pin_id_fkey";
            columns: ["pin_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
        ];
      };
      pin_links: {
        Row: {
          created_at: string;
          description: string | null;
          favicon_url: string | null;
          id: string;
          image_url: string | null;
          map_id: string;
          pin_id: string;
          sort_order: number;
          title: string | null;
          updated_at: string;
          url: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          description?: string | null;
          favicon_url?: string | null;
          id?: string;
          image_url?: string | null;
          map_id: string;
          pin_id: string;
          sort_order?: number;
          title?: string | null;
          updated_at?: string;
          url: string;
        };
        Update: {
          created_at?: string;
          description?: string | null;
          favicon_url?: string | null;
          id?: string;
          image_url?: string | null;
          map_id?: string;
          pin_id?: string;
          sort_order?: number;
          title?: string | null;
          updated_at?: string;
          url?: string;
        };
        Relationships: [
          {
            foreignKeyName: "pin_links_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pin_links_pin_id_fkey";
            columns: ["pin_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
        ];
      };
      pin_metadata: {
        Row: {
          created_at: string;
          field_key: string;
          id: string;
          map_id: string;
          pin_id: string;
          source_plugin_id: string;
          updated_at: string;
          value: NonNullable<Json>;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          field_key: string;
          id?: string;
          map_id: string;
          pin_id: string;
          source_plugin_id: string;
          updated_at?: string;
          value?: NonNullable<Json>;
        };
        Update: {
          created_at?: string;
          field_key?: string;
          id?: string;
          map_id?: string;
          pin_id?: string;
          source_plugin_id?: string;
          updated_at?: string;
          value?: NonNullable<Json>;
        };
        Relationships: [
          {
            foreignKeyName: "pin_metadata_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pin_metadata_pin_id_fkey";
            columns: ["pin_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
        ];
      };
      pin_reactions: {
        Row: {
          created_at: string;
          emoji: string;
          guest_id: string | null;
          id: string;
          map_id: string;
          pin_id: string;
          user_id: string | null;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          emoji: string;
          guest_id?: string | null;
          id?: string;
          map_id: string;
          pin_id: string;
          user_id?: string | null;
        };
        Update: {
          created_at?: string;
          emoji?: string;
          guest_id?: string | null;
          id?: string;
          map_id?: string;
          pin_id?: string;
          user_id?: string | null;
        };
        Relationships: [
          {
            foreignKeyName: "pin_reactions_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pin_reactions_pin_id_fkey";
            columns: ["pin_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
        ];
      };
      pin_slug_redirects: {
        Row: {
          created_at: string;
          map_id: string;
          pin_id: string;
          slug: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          map_id: string;
          pin_id: string;
          slug: string;
        };
        Update: {
          created_at?: string;
          map_id?: string;
          pin_id?: string;
          slug?: string;
        };
        Relationships: [
          {
            foreignKeyName: "pin_slug_redirects_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pin_slug_redirects_pin_id_fkey";
            columns: ["pin_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
        ];
      };
      pin_tags: {
        Row: {
          pin_id: string;
          tag_id: string;
        };
        ComputedFields: never;
        Insert: {
          pin_id: string;
          tag_id: string;
        };
        Update: {
          pin_id?: string;
          tag_id?: string;
        };
        Relationships: [
          {
            foreignKeyName: "pin_tags_pin_id_fkey";
            columns: ["pin_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pin_tags_tag_id_fkey";
            columns: ["tag_id"];
            isOneToOne: false;
            referencedRelation: "tags";
            referencedColumns: ["id"];
          },
        ];
      };
      pins: {
        Row: {
          created_at: string;
          created_by_user_id: string | null;
          date: string | null;
          description: string | null;
          end_date: string | null;
          geocode: Json | null;
          id: string;
          lat: number;
          lng: number;
          location_label_detail: string;
          map_id: string;
          modified_by_user_id: string | null;
          place_id: string | null;
          slug: string;
          title: string | null;
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          created_by_user_id?: string | null;
          date?: string | null;
          description?: string | null;
          end_date?: string | null;
          geocode?: Json | null;
          id?: string;
          lat: number;
          lng: number;
          location_label_detail?: string;
          map_id: string;
          modified_by_user_id?: string | null;
          place_id?: string | null;
          slug?: string;
          title?: string | null;
          updated_at?: string;
        };
        Update: {
          created_at?: string;
          created_by_user_id?: string | null;
          date?: string | null;
          description?: string | null;
          end_date?: string | null;
          geocode?: Json | null;
          id?: string;
          lat?: number;
          lng?: number;
          location_label_detail?: string;
          map_id?: string;
          modified_by_user_id?: string | null;
          place_id?: string | null;
          slug?: string;
          title?: string | null;
          updated_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "pins_created_by_user_id_fkey";
            columns: ["created_by_user_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pins_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pins_modified_by_user_id_fkey";
            columns: ["modified_by_user_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "pins_place_id_fkey";
            columns: ["place_id"];
            isOneToOne: false;
            referencedRelation: "places";
            referencedColumns: ["id"];
          },
        ];
      };
      place_enrichment_jobs: {
        Row: {
          attempts: number;
          created_at: string;
          event: string;
          id: string;
          last_error: string | null;
          payload: NonNullable<Json>;
          place_id: string;
          plugin_type_id: string;
          status: Database["public"]["Enums"]["place_enrichment_job_status"];
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          attempts?: number;
          created_at?: string;
          event?: string;
          id?: string;
          last_error?: string | null;
          payload?: NonNullable<Json>;
          place_id: string;
          plugin_type_id: string;
          status?: Database["public"]["Enums"]["place_enrichment_job_status"];
          updated_at?: string;
        };
        Update: {
          attempts?: number;
          created_at?: string;
          event?: string;
          id?: string;
          last_error?: string | null;
          payload?: NonNullable<Json>;
          place_id?: string;
          plugin_type_id?: string;
          status?: Database["public"]["Enums"]["place_enrichment_job_status"];
          updated_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "place_enrichment_jobs_place_id_fkey";
            columns: ["place_id"];
            isOneToOne: false;
            referencedRelation: "places";
            referencedColumns: ["id"];
          },
        ];
      };
      place_explore_tiles: {
        Row: {
          category_id: string;
          fetched_at: string;
          tile_deg: number;
          tile_x: number;
          tile_y: number;
        };
        ComputedFields: never;
        Insert: {
          category_id: string;
          fetched_at?: string;
          tile_deg: number;
          tile_x: number;
          tile_y: number;
        };
        Update: {
          category_id?: string;
          fetched_at?: string;
          tile_deg?: number;
          tile_x?: number;
          tile_y?: number;
        };
        Relationships: [];
      };
      place_metadata: {
        Row: {
          created_at: string;
          field_key: string;
          id: string;
          place_id: string;
          source_plugin_id: string;
          updated_at: string;
          value: NonNullable<Json>;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          field_key: string;
          id?: string;
          place_id: string;
          source_plugin_id: string;
          updated_at?: string;
          value?: NonNullable<Json>;
        };
        Update: {
          created_at?: string;
          field_key?: string;
          id?: string;
          place_id?: string;
          source_plugin_id?: string;
          updated_at?: string;
          value?: NonNullable<Json>;
        };
        Relationships: [
          {
            foreignKeyName: "place_metadata_place_id_fkey";
            columns: ["place_id"];
            isOneToOne: false;
            referencedRelation: "places";
            referencedColumns: ["id"];
          },
        ];
      };
      places: {
        Row: {
          categories: string[];
          created_at: string;
          geom: unknown;
          id: string;
          last_enriched_at: string | null;
          lat: number | null;
          lng: number | null;
          name: string | null;
          osm_tags: NonNullable<Json>;
          pin_count: number;
          primary_category: string | null;
          prominence_score: number;
          source: string;
          source_ref: string;
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          categories?: string[];
          created_at?: string;
          geom: unknown;
          id?: string;
          last_enriched_at?: string | null;
          lat?: never;
          lng?: never;
          name?: string | null;
          osm_tags?: NonNullable<Json>;
          pin_count?: number;
          primary_category?: string | null;
          prominence_score?: number;
          source?: string;
          source_ref: string;
          updated_at?: string;
        };
        Update: {
          categories?: string[];
          created_at?: string;
          geom?: unknown;
          id?: string;
          last_enriched_at?: string | null;
          lat?: never;
          lng?: never;
          name?: string | null;
          osm_tags?: NonNullable<Json>;
          pin_count?: number;
          primary_category?: string | null;
          prominence_score?: number;
          source?: string;
          source_ref?: string;
          updated_at?: string;
        };
        Relationships: [];
      };
      plugin_entity_data: {
        Row: {
          created_at: string;
          data: NonNullable<Json>;
          entity_id: string;
          entity_type: string;
          id: string;
          map_id: string | null;
          plugin_type_id: string;
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          data?: NonNullable<Json>;
          entity_id: string;
          entity_type: string;
          id?: string;
          map_id?: string | null;
          plugin_type_id: string;
          updated_at?: string;
        };
        Update: {
          created_at?: string;
          data?: NonNullable<Json>;
          entity_id?: string;
          entity_type?: string;
          id?: string;
          map_id?: string | null;
          plugin_type_id?: string;
          updated_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "plugin_entity_data_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      plugin_oauth_pending: {
        Row: {
          code_verifier: string;
          created_at: string;
          expires_at: string;
          plugin_type_id: string;
          redirect_after: string | null;
          state: string;
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          code_verifier: string;
          created_at?: string;
          expires_at: string;
          plugin_type_id: string;
          redirect_after?: string | null;
          state: string;
          user_id: string;
        };
        Update: {
          code_verifier?: string;
          created_at?: string;
          expires_at?: string;
          plugin_type_id?: string;
          redirect_after?: string | null;
          state?: string;
          user_id?: string;
        };
        Relationships: [];
      };
      plugin_sync_jobs: {
        Row: {
          attempts: number;
          created_at: string;
          entity_id: string;
          entity_type: string;
          event: string;
          id: string;
          last_error: string | null;
          map_id: string;
          payload: NonNullable<Json>;
          plugin_type_id: string;
          status: Database["public"]["Enums"]["plugin_sync_job_status"];
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          attempts?: number;
          created_at?: string;
          entity_id: string;
          entity_type?: string;
          event: string;
          id?: string;
          last_error?: string | null;
          map_id: string;
          payload?: NonNullable<Json>;
          plugin_type_id: string;
          status?: Database["public"]["Enums"]["plugin_sync_job_status"];
          updated_at?: string;
        };
        Update: {
          attempts?: number;
          created_at?: string;
          entity_id?: string;
          entity_type?: string;
          event?: string;
          id?: string;
          last_error?: string | null;
          map_id?: string;
          payload?: NonNullable<Json>;
          plugin_type_id?: string;
          status?: Database["public"]["Enums"]["plugin_sync_job_status"];
          updated_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "plugin_sync_jobs_entity_id_fkey";
            columns: ["entity_id"];
            isOneToOne: false;
            referencedRelation: "pins";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "plugin_sync_jobs_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      profile_blocks: {
        Row: {
          blocked_id: string;
          blocker_id: string;
          created_at: string;
        };
        ComputedFields: never;
        Insert: {
          blocked_id: string;
          blocker_id: string;
          created_at?: string;
        };
        Update: {
          blocked_id?: string;
          blocker_id?: string;
          created_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "profile_blocks_blocked_id_fkey";
            columns: ["blocked_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "profile_blocks_blocker_id_fkey";
            columns: ["blocker_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      profile_follows: {
        Row: {
          created_at: string;
          follower_id: string;
          following_id: string;
          status: Database["public"]["Enums"]["follow_status"];
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          follower_id: string;
          following_id: string;
          status?: Database["public"]["Enums"]["follow_status"];
        };
        Update: {
          created_at?: string;
          follower_id?: string;
          following_id?: string;
          status?: Database["public"]["Enums"]["follow_status"];
        };
        Relationships: [
          {
            foreignKeyName: "profile_follows_following_id_fkey";
            columns: ["following_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      profile_slug_redirects: {
        Row: {
          created_at: string;
          profile_id: string;
          slug: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          profile_id: string;
          slug: string;
        };
        Update: {
          created_at?: string;
          profile_id?: string;
          slug?: string;
        };
        Relationships: [
          {
            foreignKeyName: "profile_slug_redirects_profile_id_fkey";
            columns: ["profile_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      profiles: {
        Row: {
          avatar_url: string | null;
          bio: string | null;
          created_at: string;
          default_map_id: string | null;
          display_name: string | null;
          gravatar_hash: string | null;
          id: string;
          notification_email_enabled: boolean;
          notification_push_enabled: boolean;
          onboarding_completed: boolean;
          slug: string;
          suspended_at: string | null;
          updated_at: string;
          visibility: Database["public"]["Enums"]["profile_visibility"];
        };
        ComputedFields: never;
        Insert: {
          avatar_url?: string | null;
          bio?: string | null;
          created_at?: string;
          default_map_id?: string | null;
          display_name?: string | null;
          gravatar_hash?: string | null;
          id: string;
          notification_email_enabled?: boolean;
          notification_push_enabled?: boolean;
          onboarding_completed?: boolean;
          slug?: string;
          suspended_at?: string | null;
          updated_at?: string;
          visibility?: Database["public"]["Enums"]["profile_visibility"];
        };
        Update: {
          avatar_url?: string | null;
          bio?: string | null;
          created_at?: string;
          default_map_id?: string | null;
          display_name?: string | null;
          gravatar_hash?: string | null;
          id?: string;
          notification_email_enabled?: boolean;
          notification_push_enabled?: boolean;
          onboarding_completed?: boolean;
          slug?: string;
          suspended_at?: string | null;
          updated_at?: string;
          visibility?: Database["public"]["Enums"]["profile_visibility"];
        };
        Relationships: [
          {
            foreignKeyName: "profiles_default_map_fk";
            columns: ["default_map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      push_notification_outbox: {
        Row: {
          attempts: number;
          body: string | null;
          created_at: string;
          id: string;
          last_error: string | null;
          next_attempt_at: string;
          notification_id: string;
          payload: NonNullable<Json>;
          platform: string;
          provider: string;
          sent_at: string | null;
          status: Database["public"]["Enums"]["push_delivery_status"];
          title: string;
          token: string;
          updated_at: string;
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          attempts?: number;
          body?: string | null;
          created_at?: string;
          id?: string;
          last_error?: string | null;
          next_attempt_at?: string;
          notification_id: string;
          payload?: NonNullable<Json>;
          platform: string;
          provider?: string;
          sent_at?: string | null;
          status?: Database["public"]["Enums"]["push_delivery_status"];
          title: string;
          token: string;
          updated_at?: string;
          user_id: string;
        };
        Update: {
          attempts?: number;
          body?: string | null;
          created_at?: string;
          id?: string;
          last_error?: string | null;
          next_attempt_at?: string;
          notification_id?: string;
          payload?: NonNullable<Json>;
          platform?: string;
          provider?: string;
          sent_at?: string | null;
          status?: Database["public"]["Enums"]["push_delivery_status"];
          title?: string;
          token?: string;
          updated_at?: string;
          user_id?: string;
        };
        Relationships: [
          {
            foreignKeyName: "push_notification_outbox_notification_id_fkey";
            columns: ["notification_id"];
            isOneToOne: false;
            referencedRelation: "notifications";
            referencedColumns: ["id"];
          },
        ];
      };
      push_tokens: {
        Row: {
          created_at: string;
          device_id: string | null;
          id: string;
          last_seen_at: string;
          platform: string;
          provider: string;
          token: string;
          updated_at: string;
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          created_at?: string;
          device_id?: string | null;
          id?: string;
          last_seen_at?: string;
          platform: string;
          provider?: string;
          token: string;
          updated_at?: string;
          user_id: string;
        };
        Update: {
          created_at?: string;
          device_id?: string | null;
          id?: string;
          last_seen_at?: string;
          platform?: string;
          provider?: string;
          token?: string;
          updated_at?: string;
          user_id?: string;
        };
        Relationships: [];
      };
      tags: {
        Row: {
          color: string;
          created_at: string;
          icon_emoji: string | null;
          id: string;
          map_id: string;
          name: string;
          slug: string;
          updated_at: string;
        };
        ComputedFields: never;
        Insert: {
          color?: string;
          created_at?: string;
          icon_emoji?: string | null;
          id?: string;
          map_id: string;
          name: string;
          slug?: string;
          updated_at?: string;
        };
        Update: {
          color?: string;
          created_at?: string;
          icon_emoji?: string | null;
          id?: string;
          map_id?: string;
          name?: string;
          slug?: string;
          updated_at?: string;
        };
        Relationships: [
          {
            foreignKeyName: "tags_map_id_fkey";
            columns: ["map_id"];
            isOneToOne: false;
            referencedRelation: "maps";
            referencedColumns: ["id"];
          },
        ];
      };
      user_plugin_oauth_tokens: {
        Row: {
          access_token_ciphertext: string | null;
          access_token_expires_at: string | null;
          created_at: string;
          id: string;
          plugin_type_id: string;
          provider: string;
          refresh_token_ciphertext: string;
          revoked_at: string | null;
          updated_at: string;
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          access_token_ciphertext?: string | null;
          access_token_expires_at?: string | null;
          created_at?: string;
          id?: string;
          plugin_type_id: string;
          provider: string;
          refresh_token_ciphertext: string;
          revoked_at?: string | null;
          updated_at?: string;
          user_id: string;
        };
        Update: {
          access_token_ciphertext?: string | null;
          access_token_expires_at?: string | null;
          created_at?: string;
          id?: string;
          plugin_type_id?: string;
          provider?: string;
          refresh_token_ciphertext?: string;
          revoked_at?: string | null;
          updated_at?: string;
          user_id?: string;
        };
        Relationships: [];
      };
      user_plugins: {
        Row: {
          config: NonNullable<Json>;
          created_at: string;
          enabled: boolean;
          id: string;
          plugin_type_id: string;
          status: Database["public"]["Enums"]["plugin_link_status"];
          updated_at: string;
          user_id: string;
        };
        ComputedFields: never;
        Insert: {
          config?: NonNullable<Json>;
          created_at?: string;
          enabled?: boolean;
          id?: string;
          plugin_type_id: string;
          status?: Database["public"]["Enums"]["plugin_link_status"];
          updated_at?: string;
          user_id: string;
        };
        Update: {
          config?: NonNullable<Json>;
          created_at?: string;
          enabled?: boolean;
          id?: string;
          plugin_type_id?: string;
          status?: Database["public"]["Enums"]["plugin_link_status"];
          updated_at?: string;
          user_id?: string;
        };
        Relationships: [];
      };
    };
    Views: {
      [_ in never]: never;
    };
    Functions: {
      accept_map_invitation: { Args: { p_token: string }; Returns: string };
      account_deletion_summary: {
        Args: Record<PropertyKey, never>;
        Returns: Json;
      };
      approve_follow_request: {
        Args: { p_follower_id: string };
        Returns: undefined;
      };
      block_profile: { Args: { p_profile_id: string }; Returns: undefined };
      can_view_map: { Args: { p_map_id: string }; Returns: boolean };
      can_view_profile_follow_lists: {
        Args: { p_profile_id: string };
        Returns: boolean;
      };
      cancel_map_invitation: {
        Args: { p_invitation_id: string };
        Returns: undefined;
      };
      claim_push_notifications: {
        Args: { p_limit?: number };
        Returns: {
          body: string;
          id: string;
          payload: Json;
          title: string;
          token: string;
        }[];
      };
      count_open_content_reports: {
        Args: Record<PropertyKey, never>;
        Returns: number;
      };
      create_api_key: {
        Args: { p_name: string; p_scopes: string[] };
        Returns: {
          id: string;
          key: string;
          prefix: string;
        }[];
      };
      decline_follow_request: {
        Args: { p_follower_id: string };
        Returns: undefined;
      };
      decline_map_invitation: { Args: { p_token: string }; Returns: undefined };
      delete_account: { Args: { p_user_id: string }; Returns: Json };
      delete_map: { Args: { p_map_id: string }; Returns: undefined };
      enqueue_place_enrichment_job: {
        Args: {
          p_event?: string;
          p_place_id: string;
          p_plugin_type_id: string;
        };
        Returns: undefined;
      };
      follow_profile: {
        Args: { p_following_id: string };
        Returns: Database["public"]["Enums"]["follow_status"];
      };
      get_map_owner_card: {
        Args: { p_map_id: string };
        Returns: {
          avatar_url: string;
          bio: string;
          display_name: string;
          gravatar_hash: string;
          profile_id: string;
          slug: string;
        }[];
      };
      get_restricted_profile_card: {
        Args: { p_slug: string };
        Returns: {
          avatar_url: string;
          display_name: string;
          follow_status: Database["public"]["Enums"]["follow_status"];
          gravatar_hash: string;
          id: string;
          slug: string;
        }[];
      };
      get_unlisted_profile: {
        Args: { p_slug: string };
        Returns: {
          avatar_url: string;
          bio: string;
          display_name: string;
          gravatar_hash: string;
          id: string;
          slug: string;
          visibility: Database["public"]["Enums"]["profile_visibility"];
        }[];
      };
      gravatar_hash_for_email: { Args: { p_email: string }; Returns: string };
      hide_map: { Args: { p_map_id: string }; Returns: undefined };
      home_map_pin_count: { Args: { p_map_id: string }; Returns: number };
      invite_map_member: {
        Args: {
          p_invited_role: Database["public"]["Enums"]["map_member_role"];
          p_invitee_email: string;
          p_map_id: string;
        };
        Returns: string;
      };
      is_app_admin: { Args: Record<PropertyKey, never>; Returns: boolean };
      is_approved_follower: {
        Args: { p_profile_id: string };
        Returns: boolean;
      };
      is_blocked_with: { Args: { p_user_id: string }; Returns: boolean };
      is_following_profile: {
        Args: { p_following_id: string };
        Returns: boolean;
      };
      is_map_editor: { Args: { p_map_id: string }; Returns: boolean };
      is_map_member: { Args: { p_map_id: string }; Returns: boolean };
      is_map_owner: { Args: { p_map_id: string }; Returns: boolean };
      is_map_publicly_readable: {
        Args: { p_map_id: string };
        Returns: boolean;
      };
      is_pin_interaction_plugin_enabled: {
        Args: { p_map_id: string; p_plugin_type_id: string };
        Returns: boolean;
      };
      is_profile_followable: {
        Args: { p_profile_id: string };
        Returns: boolean;
      };
      is_profile_publicly_readable: {
        Args: { p_profile_id: string };
        Returns: boolean;
      };
      is_suspended: { Args: Record<PropertyKey, never>; Returns: boolean };
      list_blocked_profiles: {
        Args: Record<PropertyKey, never>;
        Returns: {
          avatar_url: string;
          blocked_at: string;
          display_name: string;
          gravatar_hash: string;
          id: string;
          slug: string;
        }[];
      };
      list_content_reports: {
        Args: { p_status?: Database["public"]["Enums"]["report_status"] };
        Returns: {
          action: Database["public"]["Enums"]["report_action"];
          comment_exists: boolean;
          created_at: string;
          details: string;
          id: string;
          map_hidden: boolean;
          map_id: string;
          map_name: string;
          reason: Database["public"]["Enums"]["report_reason"];
          reporter_name: string;
          reporter_slug: string;
          resolved_at: string;
          snapshot: Json;
          status: Database["public"]["Enums"]["report_status"];
          target_id: string;
          target_type: Database["public"]["Enums"]["report_target"];
          target_user_id: string;
          target_user_name: string;
          target_user_slug: string;
          target_user_suspended: boolean;
        }[];
      };
      list_discover_recent_public_maps: {
        Args: { p_limit?: number };
        Returns: {
          cover_url: string;
          description: string;
          icon_emoji: string;
          map_id: string;
          name: string;
          owner_avatar_url: string;
          owner_display_name: string;
          owner_gravatar_hash: string;
          owner_profile_slug: string;
          pin_count: number;
          slug: string;
          updated_at: string;
          visited_at: string;
        }[];
      };
      list_followed_recent_public_maps: {
        Args: { p_limit?: number };
        Returns: {
          cover_url: string;
          description: string;
          icon_emoji: string;
          map_id: string;
          name: string;
          owner_avatar_url: string;
          owner_display_name: string;
          owner_gravatar_hash: string;
          owner_profile_slug: string;
          pin_count: number;
          slug: string;
          updated_at: string;
          visited_at: string;
        }[];
      };
      list_pending_follow_requests: {
        Args: Record<PropertyKey, never>;
        Returns: {
          avatar_url: string;
          display_name: string;
          gravatar_hash: string;
          is_private: boolean;
          profile_id: string;
          requested_at: string;
          slug: string;
        }[];
      };
      list_profile_followers: {
        Args: { p_profile_id: string };
        Returns: {
          avatar_url: string;
          display_name: string;
          gravatar_hash: string;
          is_private: boolean;
          profile_id: string;
          slug: string;
        }[];
      };
      list_profile_following: {
        Args: { p_profile_id: string };
        Returns: {
          avatar_url: string;
          display_name: string;
          gravatar_hash: string;
          is_private: boolean;
          profile_id: string;
          slug: string;
        }[];
      };
      list_profile_map_ids: {
        Args: { p_profile_id: string };
        Returns: string[];
      };
      list_recently_edited_maps: {
        Args: { p_limit?: number };
        Returns: {
          cover_url: string;
          description: string;
          icon_emoji: string;
          map_id: string;
          name: string;
          owner_avatar_url: string;
          owner_display_name: string;
          owner_gravatar_hash: string;
          owner_profile_slug: string;
          pin_count: number;
          slug: string;
          updated_at: string;
          visited_at: string;
        }[];
      };
      list_recently_visited_maps: {
        Args: { p_limit?: number };
        Returns: {
          cover_url: string;
          description: string;
          icon_emoji: string;
          map_id: string;
          name: string;
          owner_avatar_url: string;
          owner_display_name: string;
          owner_gravatar_hash: string;
          owner_profile_slug: string;
          pin_count: number;
          slug: string;
          updated_at: string;
          visited_at: string;
        }[];
      };
      map_claim_slug: {
        Args: { p_desired: string; p_map_id: string; p_owner_id: string };
        Returns: string;
      };
      map_member_can_edit: { Args: { p_map_id: string }; Returns: boolean };
      map_owner_user_id: { Args: { p_map_id: string }; Returns: string };
      map_plugin_config_bool: {
        Args: { p_key: string; p_map_id: string; p_plugin_type_id: string };
        Returns: boolean;
      };
      map_settings_path: { Args: { p_map_id: string }; Returns: string };
      map_view_path: {
        Args: { p_map_id: string; p_view?: string };
        Returns: string;
      };
      mark_notification_read: {
        Args: { p_notification_id: string };
        Returns: undefined;
      };
      mark_notification_read_by_token: {
        Args: { p_invitation_token: string };
        Returns: undefined;
      };
      moderation_notify: {
        Args: { p_body: string; p_title: string; p_user_id: string };
        Returns: undefined;
      };
      next_unused_files: {
        Args: { p_limit?: number; p_min_age?: string };
        Returns: {
          bucket_id: string;
          path: string;
        }[];
      };
      pin_claim_slug: {
        Args: { p_desired: string; p_map_id: string; p_pin_id: string };
        Returns: string;
      };
      pin_detail_path: { Args: { p_pin_id: string }; Returns: string };
      pin_map_id: { Args: { p_pin_id: string }; Returns: string };
      places_cluster_in_bbox: {
        Args: {
          p_cell_deg?: number;
          p_east: number;
          p_limit?: number;
          p_north: number;
          p_south: number;
          p_west: number;
        };
        Returns: {
          cluster_lat: number;
          cluster_lng: number;
          place_count: number;
          top_prominence: number;
        }[];
      };
      places_in_bbox: {
        Args: {
          p_categories?: string[];
          p_east: number;
          p_limit?: number;
          p_north: number;
          p_south: number;
          p_west: number;
        };
        Returns: {
          categories: string[];
          created_at: string;
          geom: unknown;
          id: string;
          last_enriched_at: string | null;
          lat: number | null;
          lng: number | null;
          name: string | null;
          osm_tags: NonNullable<Json>;
          pin_count: number;
          primary_category: string | null;
          prominence_score: number;
          source: string;
          source_ref: string;
          updated_at: string;
        }[];
        SetofOptions: {
          from: "*";
          to: "places";
          isOneToOne: false;
          isSetofReturn: true;
        };
      };
      profile_claim_slug: {
        Args: { p_desired: string; p_profile_id: string };
        Returns: string;
      };
      profile_follow_status: {
        Args: { p_following_id: string };
        Returns: Database["public"]["Enums"]["follow_status"];
      };
      profile_follower_count: {
        Args: { p_profile_id: string };
        Returns: number;
      };
      profile_following_count: {
        Args: { p_profile_id: string };
        Returns: number;
      };
      profile_path: { Args: { p_profile_id: string }; Returns: string };
      profile_slugs: {
        Args: { p_ids: string[] };
        Returns: {
          id: string;
          slug: string;
        }[];
      };
      recompute_place_pin_count: {
        Args: { p_place_id: string };
        Returns: undefined;
      };
      recompute_place_prominence: {
        Args: { p_place_id: string };
        Returns: undefined;
      };
      record_deleted_files: {
        Args: { p_bucket_id: string; p_paths: string[] };
        Returns: number;
      };
      record_map_visit: { Args: { p_map_id: string }; Returns: undefined };
      register_push_token: {
        Args: {
          p_device_id?: string;
          p_platform: string;
          p_provider?: string;
          p_token: string;
        };
        Returns: undefined;
      };
      remove_follower: { Args: { p_follower_id: string }; Returns: undefined };
      remove_map_member: {
        Args: { p_map_id: string; p_user_id: string };
        Returns: undefined;
      };
      report_content: {
        Args: {
          p_details?: string;
          p_reason: Database["public"]["Enums"]["report_reason"];
          p_target_id: string;
          p_target_type: Database["public"]["Enums"]["report_target"];
        };
        Returns: string;
      };
      resolve_api_key: {
        Args: { p_key: string };
        Returns: {
          scopes: string[];
          user_id: string;
        }[];
      };
      resolve_content_report: {
        Args: {
          p_action: Database["public"]["Enums"]["report_action"];
          p_report_id: string;
        };
        Returns: undefined;
      };
      resolve_profile_slug: {
        Args: { p_slug: string };
        Returns: {
          canonical_slug: string;
          profile_id: string;
          redirected: boolean;
          visibility: Database["public"]["Enums"]["profile_visibility"];
        }[];
      };
      restore_map: { Args: { p_map_id: string }; Returns: undefined };
      set_map_show_on_profile: {
        Args: { p_map_id: string; p_show: boolean };
        Returns: undefined;
      };
      set_map_visibility: {
        Args: {
          p_map_id: string;
          p_visibility: Database["public"]["Enums"]["visibility"];
        };
        Returns: undefined;
      };
      set_profile_visibility: {
        Args: {
          p_visibility: Database["public"]["Enums"]["profile_visibility"];
        };
        Returns: undefined;
      };
      slugify_text: { Args: { p_raw: string }; Returns: string };
      suspend_account: { Args: { p_user_id: string }; Returns: undefined };
      tag_claim_slug: {
        Args: { p_desired: string; p_map_id: string; p_tag_id: string };
        Returns: string;
      };
      touch_map_updated_at: { Args: { p_map_id: string }; Returns: undefined };
      touch_place_explore_tile: {
        Args: {
          p_category_id: string;
          p_tile_deg: number;
          p_tile_x: number;
          p_tile_y: number;
        };
        Returns: undefined;
      };
      transfer_map_ownership: {
        Args: { p_map_id: string; p_new_owner_user_id: string };
        Returns: undefined;
      };
      transfer_map_ownership_by_email: {
        Args: { p_map_id: string; p_new_owner_email: string };
        Returns: undefined;
      };
      unblock_profile: { Args: { p_profile_id: string }; Returns: undefined };
      unfollow_profile: {
        Args: { p_following_id: string };
        Returns: undefined;
      };
      unsuspend_account: { Args: { p_user_id: string }; Returns: undefined };
      update_map_member_role: {
        Args: {
          p_map_id: string;
          p_role: Database["public"]["Enums"]["map_member_role"];
          p_user_id: string;
        };
        Returns: undefined;
      };
      upsert_osm_place: {
        Args: {
          p_categories: string[];
          p_lat: number;
          p_lng: number;
          p_name: string;
          p_osm_tags: Json;
          p_primary_category: string;
          p_source_ref: string;
        };
        Returns: string;
      };
    };
    Enums: {
      follow_status: "pending" | "approved";
      map_invitation_status: "pending" | "accepted" | "declined" | "cancelled";
      map_member_role: "owner" | "editor" | "viewer";
      map_style: "auto" | "street" | "satellite";
      map_view_segment: "map" | "blog" | "gallery";
      notification_type:
        | "map_invitation"
        | "map_invitation_accepted"
        | "map_ownership_received"
        | "pin_comment"
        | "pin_reaction"
        | "profile_follow"
        | "profile_follow_request"
        | "profile_follow_approved"
        | "content_report"
        | "moderation_notice";
      place_enrichment_job_status:
        "pending" | "processing" | "completed" | "failed";
      plugin_link_status: "disabled" | "pending" | "error" | "connected";
      plugin_sync_job_status: "pending" | "processing" | "completed" | "failed";
      profile_visibility: "public" | "unlisted" | "restricted" | "private";
      push_delivery_status: "pending" | "sent" | "failed";
      report_action:
        "dismiss" | "delete_comment" | "hide_map" | "suspend_account";
      report_reason:
        | "spam"
        | "harassment"
        | "hate"
        | "sexual"
        | "child_safety"
        | "violence"
        | "illegal"
        | "privacy"
        | "other";
      report_status: "open" | "resolved" | "dismissed";
      report_target: "profile" | "map" | "pin" | "comment";
      visibility: "public" | "unlisted" | "private";
    };
    CompositeTypes: {
      [_ in never]: never;
    };
  };
};

type DatabaseWithoutInternals = Omit<Database, "__InternalSupabase">;

type DefaultSchema = DatabaseWithoutInternals[Extract<
  keyof Database,
  "public"
>];

export type Tables<
  DefaultSchemaTableNameOrOptions extends
    | keyof (DefaultSchema["Tables"] & DefaultSchema["Views"])
    | { schema: keyof DatabaseWithoutInternals },
  TableName extends (DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals;
  }
    ? keyof (DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"] &
        DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Views"])
    : never) = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals;
}
  ? (DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"] &
      DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Views"])[TableName] extends {
      Row: infer R;
    }
    ? R
    : never
  : DefaultSchemaTableNameOrOptions extends keyof (DefaultSchema["Tables"] &
        DefaultSchema["Views"])
    ? (DefaultSchema["Tables"] &
        DefaultSchema["Views"])[DefaultSchemaTableNameOrOptions] extends {
        Row: infer R;
      }
      ? R
      : never
    : never;

export type TablesInsert<
  DefaultSchemaTableNameOrOptions extends
    keyof DefaultSchema["Tables"] | { schema: keyof DatabaseWithoutInternals },
  TableName extends (DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals;
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"]
    : never) = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals;
}
  ? DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"][TableName] extends {
      Insert: infer I;
    }
    ? I
    : never
  : DefaultSchemaTableNameOrOptions extends keyof DefaultSchema["Tables"]
    ? DefaultSchema["Tables"][DefaultSchemaTableNameOrOptions] extends {
        Insert: infer I;
      }
      ? I
      : never
    : never;

export type TablesUpdate<
  DefaultSchemaTableNameOrOptions extends
    keyof DefaultSchema["Tables"] | { schema: keyof DatabaseWithoutInternals },
  TableName extends (DefaultSchemaTableNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals;
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"]
    : never) = never,
> = DefaultSchemaTableNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals;
}
  ? DatabaseWithoutInternals[DefaultSchemaTableNameOrOptions["schema"]]["Tables"][TableName] extends {
      Update: infer U;
    }
    ? U
    : never
  : DefaultSchemaTableNameOrOptions extends keyof DefaultSchema["Tables"]
    ? DefaultSchema["Tables"][DefaultSchemaTableNameOrOptions] extends {
        Update: infer U;
      }
      ? U
      : never
    : never;

export type Enums<
  DefaultSchemaEnumNameOrOptions extends
    keyof DefaultSchema["Enums"] | { schema: keyof DatabaseWithoutInternals },
  EnumName extends (DefaultSchemaEnumNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals;
  }
    ? keyof DatabaseWithoutInternals[DefaultSchemaEnumNameOrOptions["schema"]]["Enums"]
    : never) = never,
> = DefaultSchemaEnumNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals;
}
  ? DatabaseWithoutInternals[DefaultSchemaEnumNameOrOptions["schema"]]["Enums"][EnumName]
  : DefaultSchemaEnumNameOrOptions extends keyof DefaultSchema["Enums"]
    ? DefaultSchema["Enums"][DefaultSchemaEnumNameOrOptions]
    : never;

export type CompositeTypes<
  PublicCompositeTypeNameOrOptions extends
    | keyof DefaultSchema["CompositeTypes"]
    | { schema: keyof DatabaseWithoutInternals },
  CompositeTypeName extends (PublicCompositeTypeNameOrOptions extends {
    schema: keyof DatabaseWithoutInternals;
  }
    ? keyof DatabaseWithoutInternals[PublicCompositeTypeNameOrOptions["schema"]]["CompositeTypes"]
    : never) = never,
> = PublicCompositeTypeNameOrOptions extends {
  schema: keyof DatabaseWithoutInternals;
}
  ? DatabaseWithoutInternals[PublicCompositeTypeNameOrOptions["schema"]]["CompositeTypes"][CompositeTypeName]
  : PublicCompositeTypeNameOrOptions extends keyof DefaultSchema["CompositeTypes"]
    ? DefaultSchema["CompositeTypes"][PublicCompositeTypeNameOrOptions]
    : never;

export const Constants = {
  graphql_public: {
    Enums: {},
  },
  public: {
    Enums: {
      follow_status: ["pending", "approved"],
      map_invitation_status: ["pending", "accepted", "declined", "cancelled"],
      map_member_role: ["owner", "editor", "viewer"],
      map_style: ["auto", "street", "satellite"],
      map_view_segment: ["map", "blog", "gallery"],
      notification_type: [
        "map_invitation",
        "map_invitation_accepted",
        "map_ownership_received",
        "pin_comment",
        "pin_reaction",
        "profile_follow",
        "profile_follow_request",
        "profile_follow_approved",
        "content_report",
        "moderation_notice",
      ],
      place_enrichment_job_status: [
        "pending",
        "processing",
        "completed",
        "failed",
      ],
      plugin_link_status: ["disabled", "pending", "error", "connected"],
      plugin_sync_job_status: ["pending", "processing", "completed", "failed"],
      profile_visibility: ["public", "unlisted", "restricted", "private"],
      push_delivery_status: ["pending", "sent", "failed"],
      report_action: [
        "dismiss",
        "delete_comment",
        "hide_map",
        "suspend_account",
      ],
      report_reason: [
        "spam",
        "harassment",
        "hate",
        "sexual",
        "child_safety",
        "violence",
        "illegal",
        "privacy",
        "other",
      ],
      report_status: ["open", "resolved", "dismissed"],
      report_target: ["profile", "map", "pin", "comment"],
      visibility: ["public", "unlisted", "private"],
    },
  },
} as const;
