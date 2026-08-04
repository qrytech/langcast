/**
 * Mirrors the JSON shape produced by `pipeline/src/langcast_pipeline/models.py`
 * field-for-field (snake_case included) so the web app can consume API
 * responses without a translation layer. If the Python models change, update
 * both sides together.
 */

export interface Token {
  surface: string;
  lemma: string;
  upos: string;
  feats: Record<string, string>;
}

export interface Segment {
  start: number;
  end: number;
  source_text: string;
  translated_text: string | null;
  tokens: Token[];
}

export interface Episode {
  title: string;
  audio_url: string;
  published: string | null;
  guid: string | null;
}

export interface Transcript {
  episode: Episode;
  source_lang: string;
  target_lang: string;
  segments: Segment[];
}

export interface EpisodeSummary {
  index: number;
  title: string;
  published: string | null;
  audio_url: string;
}

export type JobStatus = "pending" | "running" | "done" | "error";

export interface Job {
  status: JobStatus;
  result?: Transcript;
  error?: string;
}
