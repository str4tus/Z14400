package oit.is.team8.z14400.model;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface GroupActivityLogMapper {

  @Insert("""
      INSERT INTO group_activity_logs
          (group_id, operated_at, operator_name, action_type, target_type,
           target_identifier, target_display_name, before_value, after_value, details_json)
      VALUES
          (#{groupId}, #{operatedAt}, #{operatorName}, #{actionType}, #{targetType},
           #{targetIdentifier}, #{targetDisplayName}, #{beforeValue}, #{afterValue}, #{detailsJson})
      """)
  @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
  int insert(GroupActivityLog log);

  @Select("""
      SELECT id, group_id AS groupId, operated_at AS operatedAt, operator_name AS operatorName,
          action_type AS actionType, target_type AS targetType,
          target_identifier AS targetIdentifier, target_display_name AS targetDisplayName,
          before_value AS beforeValue, after_value AS afterValue, details_json AS detailsJson
      FROM group_activity_logs
      WHERE group_id = #{groupId} AND operated_at >= #{since}
      ORDER BY operated_at DESC, id DESC
      """)
  List<GroupActivityLog> findByGroupIdSince(
      @Param("groupId") Long groupId,
      @Param("since") LocalDateTime since);

  @Select("""
      SELECT id, group_id AS groupId, operated_at AS operatedAt, operator_name AS operatorName,
          action_type AS actionType, target_type AS targetType,
          target_identifier AS targetIdentifier, target_display_name AS targetDisplayName,
          before_value AS beforeValue, after_value AS afterValue, details_json AS detailsJson
      FROM group_activity_logs
      WHERE group_id = #{groupId}
      ORDER BY operated_at DESC, id DESC
      """)
  List<GroupActivityLog> findAllByGroupId(@Param("groupId") Long groupId);
}
