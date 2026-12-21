package demo.keycloak.ch03;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.MybatisConfiguration;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class MapperTest {
    @Test
    void customStatementsMatchInterfaces() throws Exception {
        var configuration = new MybatisConfiguration();
        var resources =
                new PathMatchingResourcePatternResolver().getResources("classpath:mapper/*.xml");
        assertTrue(resources.length > 0);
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
                            "demo.keycloak.ch03." + resource.getFilename().replace(".xml", ""));
            assertTrue(configuration.hasMapper(type));
            for (var method : type.getDeclaredMethods()) {
                assertTrue(
                        configuration.hasStatement(type.getName() + "." + method.getName()),
                        method.getName());
            }
        }
    }
}
