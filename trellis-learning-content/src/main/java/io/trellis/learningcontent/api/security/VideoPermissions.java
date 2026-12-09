package io.trellis.learningcontent.api.security;

import io.trellis.common.security.PermissionCatalog;

/**
 * Permissions of the video feature. Held by the {@code transcript-worker} role, seeded by {@code
 * db/changelog/learning-content/004-video-transcript-roles.sql}.
 */
@PermissionCatalog
public final class VideoPermissions {
  /** Record the result of a transcript request (the worker's one write). */
  public static final String RECORD = "video-transcript:record";

  private VideoPermissions() {}
}
