package io.trellis.learningcontent.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of {@code video_source}: one YouTube video, with what the worker learned about it. */
@Entity
@Table(name = "video_source")
@Getter
@Setter
@NoArgsConstructor
public class VideoSourceEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "video_source_ids")
  @SequenceGenerator(
      name = "video_source_ids",
      sequenceName = "video_source_id_seq",
      allocationSize = 1)
  @Column(name = "id", nullable = false)
  private Long id;

  @Column(name = "youtube_video_id", nullable = false, length = 11)
  private String youtubeVideoId;

  @Column(name = "title", length = 500)
  private String title;

  @Column(name = "channel_name", length = 300)
  private String channelName;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;
}
