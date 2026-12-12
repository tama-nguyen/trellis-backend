package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.application.video.port.PracticeAnswerRepository;
import io.trellis.learningcontent.domain.video.model.PracticeAnswer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Implements the practice-answer port as an append-only native insert. */
@Repository
@RequiredArgsConstructor
class JpaPracticeAnswerRepository implements PracticeAnswerRepository {
  private final VideoPracticeAnswerJpaRepository answers;
  private final JsonMapper json;

  @Override
  public PracticeAnswer append(final PracticeAnswer answer) {
    final Long id =
        answers.append(
            answer.learnerId(),
            answer.videoId().value(),
            answer.transcriptId(),
            answer.language().value(),
            answer.kind().name(),
            answer.segmentStartMs(),
            answer.segmentEndMs(),
            answer.sentence(),
            json.writeValueAsString(answer.answers()),
            answer.correctCount(),
            answer.totalCount(),
            answer.score(),
            answer.answeredAt(),
            answer.studyDate());
    return new PracticeAnswer(
        id,
        answer.learnerId(),
        answer.videoId(),
        answer.transcriptId(),
        answer.language(),
        answer.kind(),
        answer.segmentStartMs(),
        answer.segmentEndMs(),
        answer.sentence(),
        answer.answers(),
        answer.correctCount(),
        answer.totalCount(),
        answer.score(),
        answer.answeredAt(),
        answer.studyDate());
  }
}
