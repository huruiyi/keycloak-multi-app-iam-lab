package demo.keycloak.ch05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.MybatisConfiguration;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class MapperTest {
    @Test
    void customStatementsMatchInterfaces() throws Exception {
        var configuration = new MybatisConfiguration();
        var resolver = new PathMatchingResourcePatternResolver();
        var resources =
                java.util.stream.Stream.concat(
                                java.util.Arrays.stream(
                                        resolver.getResources("classpath:mapper/*.xml")),
                                java.util.Arrays.stream(
                                        resolver.getResources("classpath:directory/*.xml")))
                        .toArray(org.springframework.core.io.Resource[]::new);
        assertEquals(3, resources.length);
        for (var resource : resources) {
            try (var stream = resource.getInputStream()) {
                new XMLMapperBuilder(
                                stream,
                                configuration,
                                resource.toString(),
                                configuration.getSqlFragments())
                        .parse();
            }
            var type =
                    Class.forName(
                            "demo.keycloak.ch05." + resource.getFilename().replace(".xml", ""));
            assertTrue(configuration.hasMapper(type));
            for (var method : type.getDeclaredMethods()) {
                assertTrue(
                        configuration.hasStatement(type.getName() + "." + method.getName()),
                        method.getName());
            }
        }
    }

    @Test
    void approvalAndRetryUseTheSameVisibilityFilter() {
        var mapper = org.mockito.Mockito.mock(RecordMapper.class);
        var store = new BusinessStore(mapper);
        var scope = Permissions.Scope.OWN;
        var query =
                org.mockito.Mockito.when(
                        mapper.approve(1L, 2L, 0L, java.util.List.of(-1L), "owner", "OWN"));
        query.thenReturn(1, 0);
        org.mockito.Mockito.when(
                        mapper.approved(1L, 2L, 0L, java.util.List.of(-1L), "owner", "OWN"))
                .thenReturn(true);
        assertTrue(store.approve(1L, 2L, 0L, java.util.List.of(), "owner", scope));
        assertFalse(store.approve(1L, 2L, 0L, java.util.List.of(), "owner", scope));
        var denied =
                assertThrows(
                        BusinessException.class,
                        () -> store.approve(1L, 2L, 0L, java.util.List.of(), "other", scope));
        assertEquals(BusinessException.Kind.MISSING, denied.kind);
        var errors = new RequestErrors();
        assertEquals(404, errors.businessJson(denied).getStatusCode().value());
        assertEquals(404, errors.businessPage(denied).getStatus().value());
    }
}
