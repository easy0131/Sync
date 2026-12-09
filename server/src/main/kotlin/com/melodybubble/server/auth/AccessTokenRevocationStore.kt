package com.melodybubble.server.auth

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.sql.Timestamp

/** Shared by REST and STOMP on every instance; an allowed result is never cached locally. */
@Service
class AccessTokenRevocationStore(private val jdbc: JdbcTemplate) {
    fun isAllowed(session: JwtSession): Boolean = jdbc.queryForObject(
        """SELECT ? > statement_timestamp()
           AND EXISTS (SELECT 1 FROM users WHERE id=?)
           AND NOT EXISTS (SELECT 1 FROM revoked_access_tokens WHERE token_hash=?)""",
        Boolean::class.java, Timestamp.from(session.expiresAt), session.userId, tokenHash(session),
    ) == true

    fun revoke(session: JwtSession) {
        // JdbcTemplate participates in AuthService.logout's transaction with refresh-token revocation.
        // Repeated logout must not shorten the retention of an existing revocation.
        jdbc.update(
            """INSERT INTO revoked_access_tokens(token_hash,expires_at) VALUES (?,?)
               ON CONFLICT(token_hash) DO UPDATE SET
                 expires_at=GREATEST(revoked_access_tokens.expires_at,excluded.expires_at)""",
            tokenHash(session), Timestamp.from(session.expiresAt),
        )
    }

    @Scheduled(fixedDelay = 3_600_000)
    fun pruneExpired() {
        // The DB also checks JWT expiry above, so cleanup cannot revive an expired token.
        jdbc.update("DELETE FROM revoked_access_tokens WHERE expires_at < statement_timestamp() - interval '1 day'")
    }

    private fun tokenHash(session: JwtSession): String = MessageDigest.getInstance("SHA-256")
        .digest("${session.userId}\u0000${session.tokenId}".toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
