package demo.keycloak.ch05;

import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;

import demo.keycloak.ch05.DemoApplication.Settings;

import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@Configuration(proxyBeanMethods = false)
class DirectoryConfig {
    @Bean
    DirectoryMapper directoryReader(Settings settings) throws Exception {
        var source =
                new DriverManagerDataSource(
                        settings.directoryUrl(), "directory_reader", settings.directoryPassword());
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setMapperLocations(new ClassPathResource("directory/DirectoryMapper.xml"));
        return new SqlSessionTemplate(factory.getObject()).getMapper(DirectoryMapper.class);
    }
}
