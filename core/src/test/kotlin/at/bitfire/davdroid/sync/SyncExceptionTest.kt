/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.sync

import at.bitfire.davdroid.resource.local.LocalResource
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.ktor.http.Url
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SyncExceptionTest {

    @Test
    fun `withExceptionContext() passes through CancellationException`() = runTest {
        val local = mockk<LocalResource>()
        val e = CancellationException()

        val result = shouldThrowAny {
            local.withExceptionContext {
                throw e
            }
        }

        result shouldBeSameInstanceAs e
    }

    @Test
    fun `withExceptionContext() passes through nested CancellationException`() = runTest {
        val local = mockk<LocalResource>()
        val remote = Url("https://example.com")
        val e = CancellationException()

        val result = shouldThrowAny {
            local.withExceptionContext {
                remote.withExceptionContext {
                    throw e
                }
            }
        }

        result shouldBeSameInstanceAs e
    }

    @Test
    fun `withExceptionContext() passes through InterruptedException`() = runTest {
        val remote = Url("https://example.com")
        val e = InterruptedException()

        val result = shouldThrowAny {
            remote.withExceptionContext {
                throw e
            }
        }

        result shouldBeSameInstanceAs e
    }

    @Test
    fun `withExceptionContext() keeps innermost local resource`() = runTest {
        val outer = mockk<LocalResource>()
        val inner = mockk<LocalResource>()
        val e = Exception()

        val result = shouldThrowAny {
            outer.withExceptionContext {
                inner.withExceptionContext {
                    throw e
                }
            }
        }

        result.unwrapContext() shouldBe SyncExceptionContext(e, localResource = inner)
    }

    @Test
    fun `withExceptionContext() records local and inner remote resource`() = runTest {
        val local = mockk<LocalResource>()
        val remote = Url("https://example.com")
        val e = Exception()

        val result = shouldThrowAny {
            local.withExceptionContext {
                remote.withExceptionContext {
                    throw e
                }
            }
        }

        result.unwrapContext() shouldBe SyncExceptionContext(e, localResource = local, remoteResource = remote)
    }

    @Test
    fun `withExceptionContext() records remote and inner local resource`() = runTest {
        val remote = Url("https://example.com")
        val local = mockk<LocalResource>()
        val e = Exception()

        val result = shouldThrowAny {
            remote.withExceptionContext {
                local.withExceptionContext {
                    throw e
                }
            }
        }

        result.unwrapContext() shouldBe SyncExceptionContext(e, localResource = local, remoteResource = remote)
    }

    @Test
    fun `withExceptionContext() keeps innermost remote resource`() = runTest {
        val outer = Url("https://example.com/outer")
        val inner = Url("https://example.com/inner")
        val e = Exception()

        val result = shouldThrowAny {
            outer.withExceptionContext {
                inner.withExceptionContext {
                    throw e
                }
            }
        }

        result.unwrapContext() shouldBe SyncExceptionContext(e, remoteResource = inner)
    }


    @Test
    fun `unwrapContext() returns cause and resources`() = runTest {
        val e = Exception()
        val local = mockk<LocalResource>()
        val remote = Url("https://example.com")

        val context = shouldThrowAny {
            local.withExceptionContext {
                remote.withExceptionContext {
                    throw e
                }
            }
        }.unwrapContext()

        context shouldBe SyncExceptionContext(e, localResource = local, remoteResource = remote)
    }

    @Test
    fun `unwrapContext() of plain exception has no resources`() {
        val e = Exception()

        val context = e.unwrapContext()

        context shouldBe SyncExceptionContext(e)
    }

}
