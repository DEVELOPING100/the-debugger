package ca.unb.labline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.unb.labline.controller.dto.DashboardResponse;
import ca.unb.labline.model.Category;
import ca.unb.labline.model.HelpRequest;
import ca.unb.labline.model.RequestStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class DashboardServiceTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 7, 10, 0);

    private static HelpRequest request(String category, RequestStatus status,
            int waitMinutes, boolean claimed) {
        HelpRequest request = mock(HelpRequest.class);
        Category cat = mock(Category.class);
        when(cat.getName()).thenReturn(category);
        when(request.getCategory()).thenReturn(cat);
        when(request.getStatus()).thenReturn(status);
        when(request.getTimeJoined()).thenReturn(START);
        when(request.getTimeClaimed())
                .thenReturn(claimed ? START.plusMinutes(waitMinutes) : null);
        return request;
    }

    @Test
    void build_averagesWaitOverClaimedRequestsOnly() {
        List<HelpRequest> requests = List.of(
                request("Git", RequestStatus.RESOLVED, 5, true),
                request("Git", RequestStatus.CLAIMED, 10, true),
                request("Setup", RequestStatus.WAITING, 0, false));

        DashboardResponse result = DashboardService.build("Lab 1", requests);

        assertEquals(7.5, result.averageWaitMinutes(), 0.001);
        assertEquals(3, result.totalRequests());
        assertEquals(1, result.resolvedCount());
    }

    @Test
    void build_averageIsNullWhenNobodyHasBeenClaimed() {
        List<HelpRequest> requests = List.of(
                request("Git", RequestStatus.WAITING, 0, false));

        DashboardResponse result = DashboardService.build("Lab 1", requests);

        assertNull(result.averageWaitMinutes());
    }

    @Test
    void build_ranksCategoriesByCountThenName() {
        List<HelpRequest> requests = List.of(
                request("Setup", RequestStatus.WAITING, 0, false),
                request("Git", RequestStatus.WAITING, 0, false),
                request("Git", RequestStatus.WAITING, 0, false),
                request("Arrays", RequestStatus.WAITING, 0, false));

        DashboardResponse result = DashboardService.build("Lab 1", requests);

        assertEquals("Git", result.topCategories().get(0).category());
        assertEquals(2, result.topCategories().get(0).count());
        assertEquals("Arrays", result.topCategories().get(1).category());
        assertEquals("Setup", result.topCategories().get(2).category());
    }

    @Test
    void build_handlesAnEmptySession() {
        DashboardResponse result = DashboardService.build("Lab 1", List.of());

        assertEquals(0, result.totalRequests());
        assertNull(result.averageWaitMinutes());
        assertEquals(0, result.topCategories().size());
    }
}