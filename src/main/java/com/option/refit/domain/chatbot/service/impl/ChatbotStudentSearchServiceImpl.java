package com.option.refit.domain.chatbot.service.impl;

import com.option.refit.domain.chatbot.dto.response.ChatbotStudentResponse;
import com.option.refit.domain.chatbot.service.ChatbotStudentSearchService;
import com.option.refit.domain.chatbot.service.ChatbotTeacherValidator;
import com.option.refit.domain.classroom.entity.ClassRoomEntity;
import com.option.refit.domain.classroom.repository.ClassRoomMemberRepository;
import com.option.refit.domain.classroom.repository.ClassRoomRepository;
import com.option.refit.domain.classroom.service.ClassRoomStudentListService;
import com.option.refit.domain.user.entity.User;
import com.option.refit.domain.user.repository.UserRepository;
import com.option.refit.global.error.chatbotError.exception.ChatbotStudentNotFoundException;
import com.option.refit.global.error.chatbotError.exception.InvalidSearchNameException;
import com.option.refit.global.error.userError.exception.UserNotFoundException;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.Locale;
import java.util.function.Predicate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatbotStudentSearchServiceImpl implements ChatbotStudentSearchService {

    // 이름 일부만 입력했을 때("김" 등) 한 번에 돌려주는 최대 학생 수
    public static final int PARTIAL_MATCH_LIMIT = 20;

    private final ChatbotTeacherValidator teacherValidator;
    private final UserRepository userRepository;
    private final ClassRoomRepository classRoomRepository;
    private final ClassRoomMemberRepository memberRepository;
    private final ClassRoomStudentListService studentListService;

    @Override
    public List<ChatbotStudentResponse> searchStudents(JwtPrincipal principal, String name) {
        teacherValidator.requireTeacher(principal);

        // 이름이 비어 있으면 모든 학생이 매칭되므로 400
        if (name == null || name.isBlank()) {
            throw new InvalidSearchNameException();
        }

        String keyword = name.trim().toLowerCase(Locale.ROOT);
        List<ChatbotStudentResponse> found = collectStudents(
                principal, studentName -> studentName.toLowerCase(Locale.ROOT).contains(keyword));

        if (found.isEmpty()) {
            throw new ChatbotStudentNotFoundException();
        }
        return found;
    }

    @Override
    public List<ChatbotStudentResponse> findMentionedStudents(JwtPrincipal principal, String message) {
        teacherValidator.requireTeacher(principal);

        String text = message.toLowerCase(Locale.ROOT);
        return collectStudents(principal, studentName -> text.contains(studentName.toLowerCase(Locale.ROOT)));
    }

    @Override
    public List<ChatbotStudentResponse> findStudentsByPartialName(JwtPrincipal principal, String message) {
        teacherValidator.requireTeacher(principal);

        List<String> words = Arrays.stream(message.toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(word -> !word.isBlank())
                .toList();
        if (words.isEmpty()) {
            return List.of();
        }
        return collectStudents(principal, studentName -> {
            String lowerName = studentName.toLowerCase(Locale.ROOT);
            return words.stream().anyMatch(lowerName::contains);
        }).stream().limit(PARTIAL_MATCH_LIMIT).toList();
    }

    // 모든 수업의 학생 이름을 한 번에 조회해 이름이 맞는 수업만 찾고, 그 수업만 결석·보강 횟수까지 조회한다
    private List<ChatbotStudentResponse> collectStudents(JwtPrincipal principal, Predicate<String> nameFilter) {
        User teacher = userRepository.findByIdAndDeletedAtIsNull(principal.userId())
                .orElseThrow(UserNotFoundException::new);

        List<ClassRoomEntity> classes = classRoomRepository.findAllByTeacher_IdOrderByCreatedAtDesc(teacher.getId());
        if (classes.isEmpty()) {
            return List.of();
        }

        List<Long> classIds = classes.stream().map(ClassRoomEntity::getId).toList();
        Set<Long> matchedClassIds = memberRepository
                .findAllByClassroom_IdInAndLeftAtIsNullAndUser_DeletedAtIsNull(classIds)
                .stream()
                .filter(member -> nameFilter.test(member.getUser().getName()))
                .map(member -> member.getClassroom().getId())
                .collect(Collectors.toSet());

        return classes.stream()
                .filter(classroom -> matchedClassIds.contains(classroom.getId()))
                .flatMap(classroom -> studentListService.getStudents(classroom.getId(), teacher).stream()
                        .filter(student -> nameFilter.test(student.name()))
                        .map(student -> new ChatbotStudentResponse(
                                student.studentId(),
                                student.name(),
                                student.profileImageUrl(),
                                classroom.getId(),
                                classroom.getName(),
                                student.absenceCount(),
                                student.makeupCount(),
                                student.lastAbsenceDate())))
                .toList();
    }
}
