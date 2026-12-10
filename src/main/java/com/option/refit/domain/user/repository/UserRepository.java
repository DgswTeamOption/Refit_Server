package com.option.refit.domain.user.repository;


import com.option.refit.domain.user.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmailId(String emailId);

    boolean existsByEmailIdAndDeletedAtIsNull(String emailId);

    Optional<User> findByEmailId(String emailId);

    Optional<User> findByEmailIdAndDeletedAtIsNull(String emailId);

    Optional<User> findByIdAndDeletedAtIsNull(Long id);

    // 해당 업로드 파일(/uploads/...)을 프로필 이미지로 쓰는 활성 사용자가 있는지 (파일 삭제 전 확인)
    boolean existsByProfileImageUrlEndingWithAndDeletedAtIsNull(String imageUrl);
}
