package com.option.refit.domain.file.service.impl;

import com.option.refit.domain.classroom.repository.ClassRoomRepository;
import com.option.refit.domain.file.entity.FileEntity;
import com.option.refit.domain.file.repository.FileRepository;
import com.option.refit.domain.file.service.FileDeleteService;
import com.option.refit.domain.user.repository.UserRepository;
import com.option.refit.global.error.fileError.exception.FileAccessDeniedException;
import com.option.refit.global.error.fileError.exception.FileDeleteFailedException;
import com.option.refit.global.error.fileError.exception.FileInUseException;
import com.option.refit.global.error.fileError.exception.InvalidFilePathException;
import com.option.refit.global.error.fileError.exception.UploadedFileNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Service
@Slf4j
public class FileDeleteServiceImpl implements FileDeleteService {

    private final FileRepository fileRepository;
    private final ClassRoomRepository classRoomRepository;
    private final UserRepository userRepository;

    private final Path uploadDirectory;

    public FileDeleteServiceImpl(
            FileRepository fileRepository,
            ClassRoomRepository classRoomRepository,
            UserRepository userRepository,
            @Value("${file.upload-dir:${user.home}/uploads}") String uploadDir
    ) {
        this.fileRepository = fileRepository;
        this.classRoomRepository = classRoomRepository;
        this.userRepository = userRepository;
        this.uploadDirectory = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    @Transactional
    public void deleteFile(Long fileId, Long loginUserId) {
        FileEntity file = fileRepository.findById(fileId)
                .orElseThrow(UploadedFileNotFoundException::new);

        // 파일을 업로드한 사용자만 삭제 가능
        if (file.getUser().getId() == null
                || !file.getUser().getId().equals(loginUserId)) {
            throw new FileAccessDeniedException();
        }

        // 수업 배너(FK)나 프로필 이미지(URL)로 사용 중인 파일은 지우면 화면이 깨지므로 409
        // (배너 교체·삭제 또는 프로필 이미지 변경을 먼저 해야 함)
        if (classRoomRepository.existsByBannerImage_Id(fileId)
                || userRepository.existsByProfileImageUrlEndingWithAndDeletedAtIsNull(file.getImageUrl())) {
            throw new FileInUseException();
        }

        Path filePath = uploadDirectory.resolve(file.getStoredFileName()).normalize();
        Path tempPath = uploadDirectory.resolve(file.getStoredFileName() + ".deleting").normalize();

        validatePath(filePath);
        validatePath(tempPath);

        boolean moved = false;

        try {
            if (Files.exists(filePath)) {
                Files.move(filePath, tempPath);
                moved = true;
            }

            fileRepository.delete(file);

            registerFileCleanup(filePath, moved ? tempPath : null);
        } catch (IOException | RuntimeException e) {
            if (moved) {
                restoreFile(filePath, tempPath);
            }
            throw new FileDeleteFailedException(e);
        }
    }

    // 파일 경로가 업로드 폴더 안에 있는지 확인
    private void validatePath(Path path) {
        if (!path.startsWith(uploadDirectory)) {
            throw new InvalidFilePathException();
        }
    }

    // DB 트랜잭션 결과에 따라 임시 파일 처리
    private void registerFileCleanup(Path filePath, Path tempPath) {
        if (tempPath == null) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            Files.deleteIfExists(tempPath);
                        } catch (IOException e) {
                            log.warn("임시 파일 삭제 실패: {}", tempPath, e);
                        }
                    }

                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) {
                            restoreFile(filePath, tempPath);
                        }
                    }
                }
        );
    }

    // 임시 파일을 원래 경로로 복구
    private void restoreFile(Path filePath, Path tempPath) {
        if (tempPath == null || !Files.exists(tempPath)) {
            return;
        }

        try {
            Files.move(tempPath, filePath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("파일 복구 실패: {}", filePath, e);
        }
    }
}