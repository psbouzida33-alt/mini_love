package app.minilove.android.data

import app.minilove.android.core.crypto.KeystoreVault
import app.minilove.android.core.crypto.LocalVault
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {
    @Binds fun vault(vault: KeystoreVault): LocalVault
    @Binds fun coupleRepository(repository: LiveCoupleRepository): CoupleRepository
}
