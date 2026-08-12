package com.srealm.contentstudio.repository;
import com.srealm.contentstudio.domain.YoutubeOAuthState;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface YoutubeOAuthStateRepository extends JpaRepository<YoutubeOAuthState,Long>{ Optional<YoutubeOAuthState> findByStateHash(String hash); }
