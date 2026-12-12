package io.trellis.learningcontent.api.security;

import io.trellis.common.security.PermissionCatalog;

/**
 * Permissions of the video feature. {@link #RECORD} is held by the {@code transcript-worker} role
 * ({@code 004-video-transcript-roles.sql}); {@link #STUDY} is held by {@code learner} and {@code
 * platform-admin} ({@code 009-video-study-roles.sql}).
 */
@PermissionCatalog
public final class VideoPermissions {
  /** Record the result of a transcript or translation request (the worker's writes). */
  public static final String RECORD = "video-transcript:record";

  /** Use the signed-in learner endpoints of the video study feature. */
  public static final String STUDY = "video-study:use";

  private VideoPermissions() {}
}
