package us.mikeandwan.photos.data.repository

import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import us.mikeandwan.photos.data.api.ConfigApiClient
import us.mikeandwan.photos.data.database.MawDatabase
import us.mikeandwan.photos.data.database.ScaleDao
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.UserStatus

@Singleton
class ConfigRepository
    @Inject
    constructor(
        private val api: ConfigApiClient,
        private val db: MawDatabase,
        private val scaleDao: ScaleDao,
        private val apiErrorHandler: ApiErrorHandler,
    ) {
        companion object {
            private const val ERR_MSG_LOAD_SCALES =
                "Unable to load configuration data at this time.  Please try again later."

            private const val ERR_MSG_ACCOUNT_STATUS =
                "Unable to verify account status at this time.  Please try again later."
        }

        private val _userStatus = MutableStateFlow<UserStatus>(UserStatus.Unknown)
        val userStatus = _userStatus.asStateFlow()

        fun clearUserStatus() {
            _userStatus.value = UserStatus.Unknown
        }

        // the answer lands in userStatus, which is what everything that cares about it watches
        suspend fun getUserStatus() {
            apiErrorHandler.toCallStatus(api.getAccountStatus(), ERR_MSG_ACCOUNT_STATUS) { status ->
                val userStatus = if (status.status == "active") {
                    UserStatus.Active(status.isAdmin)
                } else {
                    UserStatus.Inactive
                }

                _userStatus.value = userStatus
            }
        }

        /**
         * Fetches the scales when none have been saved yet - they are what every media file is
         * filed under, so nothing else can be saved without them.
         */
        suspend fun ensureScales(): ExternalCallStatus<Unit> {
            if (scaleDao.getScales().first().isNotEmpty()) {
                return ExternalCallStatus.Success(Unit)
            }

            return apiErrorHandler.toCallStatus(api.getScales(), ERR_MSG_LOAD_SCALES) { scales ->
                db.withTransaction {
                    scaleDao.upsert(scales.map { s -> s.toDatabaseScale() })
                }
            }
        }

        fun us.mikeandwan.photos.data.api.Scale.toDatabaseScale(): us.mikeandwan.photos.data.database.Scale =
            us.mikeandwan.photos.data.database.Scale(
                this.id,
                this.code,
                this.width,
                this.height,
                this.fillsDimensions,
            )
    }
