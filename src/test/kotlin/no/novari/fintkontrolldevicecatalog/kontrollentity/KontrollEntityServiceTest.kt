package no.novari.fintkontrolldevicecatalog.kontrollentity

import no.fintlabs.opa.AuthorizationClient
import no.novari.fintkontrolldevicecatalog.entity.Device
import no.novari.fintkontrolldevicecatalog.entity.DeviceGroup
import no.novari.fintkontrolldevicecatalog.entity.DeviceGroupMembershipRepository
import no.novari.fintkontrolldevicecatalog.entity.DeviceGroupRepository
import no.novari.fintkontrolldevicecatalog.entity.DeviceRepository
import no.novari.fintkontrolldevicecatalog.service.CacheService
import no.novari.fintkontrolldevicecatalog.service.KontrollEntityMappingService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification

class KontrollEntityServiceTest {
    private val authorizationClient = mock(AuthorizationClient::class.java)
    private val cacheService = mock(CacheService::class.java)
    private val deviceRepository = mock(DeviceRepository::class.java)
    private val groupRepository = mock(DeviceGroupRepository::class.java)
    private val membershipRepository = mock(DeviceGroupMembershipRepository::class.java)
    private val service = KontrollEntityService(
        authorizationClient,
        cacheService,
        deviceRepository,
        groupRepository,
        membershipRepository,
        KontrollEntityMappingService(),
    )

    @Test
    fun `both group lists use default name sort before pagination`() {
        `when`(groupRepository.findAll(any<Specification<DeviceGroup>>(), any(Pageable::class.java)))
            .thenReturn(PageImpl(emptyList<DeviceGroup>()))
        val request = PageRequest.of(2, 5)

        service.findAllGroupsPaged(request, null, null, null)
        service.findAllValidKontrollDeviceGroupsPaged(request, null, null, null)

        val pageable = ArgumentCaptor.forClass(Pageable::class.java)
        verify(groupRepository, org.mockito.Mockito.times(2))
            .findAll(any<Specification<DeviceGroup>>(), pageable.capture())
        pageable.allValues.forEach { assertDefaultSort(it, request, "") }
    }

    @Test
    fun `group list preserves caller sort`() {
        `when`(groupRepository.findAll(any<Specification<DeviceGroup>>(), any(Pageable::class.java)))
            .thenReturn(PageImpl(emptyList<DeviceGroup>()))
        val request = PageRequest.of(0, 20, Sort.by(Sort.Order.desc("platform")))

        service.findAllGroupsPaged(request, null, null, null)

        val pageable = ArgumentCaptor.forClass(Pageable::class.java)
        verify(groupRepository).findAll(any<Specification<DeviceGroup>>(), pageable.capture())
        assertSame(request, pageable.value)
    }

    @Test
    fun `device list uses default name sort and preserves caller sort`() {
        `when`(deviceRepository.findAll(any(Pageable::class.java)))
            .thenReturn(PageImpl(emptyList<Device>()))
        val request = PageRequest.of(1, 7)
        val customRequest = PageRequest.of(1, 7, Sort.by(Sort.Order.desc("serialNumber")))

        service.findAllDevicesPaged(request)
        service.findAllDevicesPaged(customRequest)

        val pageable = ArgumentCaptor.forClass(Pageable::class.java)
        verify(deviceRepository, org.mockito.Mockito.times(2)).findAll(pageable.capture())
        assertDefaultSort(pageable.allValues[0], request, "")
        assertSame(customRequest, pageable.allValues[1])
    }

    @Test
    fun `group members use device name sort with and without search`() {
        val request = PageRequest.of(1, 7)
        val expected = PageRequest.of(1, 7, Sort.by(
            Sort.Order.asc("device.name").ignoreCase(), Sort.Order.asc("device.id"),
        ))
        `when`(membershipRepository.getDevicesInDeviceGroupByDeviceGroupIdPaged(3L, expected))
            .thenReturn(PageImpl(emptyList<Device>()))
        `when`(membershipRepository.getDevicesInDeviceGroupByDeviceGroupIdPagedWithSearch(
            3L, "apple", expected,
        )).thenReturn(PageImpl(emptyList<Device>()))

        service.findDevicesInDeviceGroupByDeviceGroupId(3L, request, null)
        service.findDevicesInDeviceGroupByDeviceGroupId(3L, request, " apple ")

        verify(membershipRepository).getDevicesInDeviceGroupByDeviceGroupIdPaged(3L, expected)
        verify(membershipRepository).getDevicesInDeviceGroupByDeviceGroupIdPagedWithSearch(3L, "apple", expected)
    }

    @Test
    fun `member caller sort uses device fields instead of default sort`() {
        val request = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("name"), Sort.Order.asc("device.id")))
        val expected = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("device.name"), Sort.Order.asc("device.id")))
        `when`(membershipRepository.getDevicesInDeviceGroupByDeviceGroupIdPaged(3L, expected))
            .thenReturn(PageImpl(emptyList<Device>()))

        service.findDevicesInDeviceGroupByDeviceGroupId(3L, request, null)

        verify(membershipRepository).getDevicesInDeviceGroupByDeviceGroupIdPaged(3L, expected)
    }

    private fun assertDefaultSort(actual: Pageable, requested: Pageable, prefix: String) {
        assertEquals(requested.pageNumber, actual.pageNumber)
        assertEquals(requested.pageSize, actual.pageSize)
        val orders = actual.sort.toList()
        assertEquals(listOf("${prefix}name", "${prefix}id"), orders.map { it.property })
        assertEquals(listOf(Sort.Direction.ASC, Sort.Direction.ASC), orders.map { it.direction })
        assertEquals(listOf(true, false), orders.map { it.isIgnoreCase })
    }
}
