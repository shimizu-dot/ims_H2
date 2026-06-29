package com.example.IMS.mapper;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com.example.IMS.entity.AuditLog;

@Mapper
public interface AuditLogMapper {

    @Insert("""
            INSERT INTO audit_logs
            (action, entity_type, entity_id, user_id, old_value, new_value, ip_address, status, error_message, created_at)
            VALUES
            (#{action}, #{entityType}, #{entityId}, #{userId}, #{oldValue}, #{newValue}, #{ipAddress}, #{status}, #{errorMessage}, CURRENT_TIMESTAMP)
            """)
    void insert(AuditLog auditLog);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM audit_logs
            WHERE 1=1
              <if test='dateFrom != null'>
                AND CAST(created_at AS DATE) <![CDATA[>=]]> #{dateFrom}
              </if>
              <if test='dateTo != null'>
                AND CAST(created_at AS DATE) <![CDATA[<=]]> #{dateTo}
              </if>
              <if test='action != null and action != ""'>
                AND action = #{action}
              </if>
              <if test='entityType != null and entityType != ""'>
                AND entity_type = #{entityType}
              </if>
              <if test='userId != null and userId != ""'>
                AND user_id LIKE CONCAT('%', #{userId}, '%')
              </if>
            </script>
            """)
    long countByCondition(@Param("dateFrom") LocalDate dateFrom,
                          @Param("dateTo") LocalDate dateTo,
                          @Param("action") String action,
                          @Param("entityType") String entityType,
                          @Param("userId") String userId);

    @Select("""
            <script>
            SELECT id, action, entity_type, entity_id, user_id, old_value, new_value, ip_address, status, error_message, created_at
            FROM audit_logs
            WHERE 1=1
              <if test='dateFrom != null'>
                AND CAST(created_at AS DATE) <![CDATA[>=]]> #{dateFrom}
              </if>
              <if test='dateTo != null'>
                AND CAST(created_at AS DATE) <![CDATA[<=]]> #{dateTo}
              </if>
              <if test='action != null and action != ""'>
                AND action = #{action}
              </if>
              <if test='entityType != null and entityType != ""'>
                AND entity_type = #{entityType}
              </if>
              <if test='userId != null and userId != ""'>
                AND user_id LIKE CONCAT('%', #{userId}, '%')
              </if>
            ORDER BY created_at DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    @Results(id = "auditLogResultMap", value = {
            @Result(property = "id", column = "id"),
            @Result(property = "action", column = "action"),
            @Result(property = "entityType", column = "entity_type"),
            @Result(property = "entityId", column = "entity_id"),
            @Result(property = "userId", column = "user_id"),
            @Result(property = "oldValue", column = "old_value"),
            @Result(property = "newValue", column = "new_value"),
            @Result(property = "ipAddress", column = "ip_address"),
            @Result(property = "status", column = "status"),
            @Result(property = "errorMessage", column = "error_message"),
            @Result(property = "createdAt", column = "created_at")
    })
    List<AuditLog> searchPage(@Param("dateFrom") LocalDate dateFrom,
                              @Param("dateTo") LocalDate dateTo,
                              @Param("action") String action,
                              @Param("entityType") String entityType,
                              @Param("userId") String userId,
                              @Param("limit") int limit,
                              @Param("offset") long offset);

    @Delete("""
            <script>
            DELETE FROM audit_logs
            WHERE id IN
            <foreach collection='ids' item='id' open='(' separator=',' close=')'>
              #{id}
            </foreach>
            </script>
            """)
    int deleteByIds(@Param("ids") List<Long> ids);
}
