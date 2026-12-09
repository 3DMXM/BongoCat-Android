#ifndef BONGO_CAT_GL_API_H
#define BONGO_CAT_GL_API_H

#include "bongo_cat/common.h"
#include <GLES3/gl3.h>

typedef struct BongoCatGL {
    GLuint (GL_APIENTRY *create_shader)(GLenum type);
    void (GL_APIENTRY *shader_source)(GLuint shader, GLsizei count, const GLchar *const *string, const GLint *length);
    void (GL_APIENTRY *compile_shader)(GLuint shader);
    void (GL_APIENTRY *get_shader_iv)(GLuint shader, GLenum pname, GLint *params);
    void (GL_APIENTRY *get_shader_log)(GLuint shader, GLsizei bufSize, GLsizei *length, GLchar *infoLog);
    GLuint (GL_APIENTRY *create_program)(void);
    void (GL_APIENTRY *attach_shader)(GLuint program, GLuint shader);
    void (GL_APIENTRY *link_program)(GLuint program);
    void (GL_APIENTRY *get_program_iv)(GLuint program, GLenum pname, GLint *params);
    void (GL_APIENTRY *get_program_log)(GLuint program, GLsizei bufSize, GLsizei *length, GLchar *infoLog);
    void (GL_APIENTRY *delete_shader)(GLuint shader);
    void (GL_APIENTRY *delete_program)(GLuint program);
    void (GL_APIENTRY *use_program)(GLuint program);
    void (GL_APIENTRY *gen_vertex_arrays)(GLsizei n, GLuint *arrays);
    void (GL_APIENTRY *bind_vertex_array)(GLuint array);
    void (GL_APIENTRY *delete_vertex_arrays)(GLsizei n, const GLuint *arrays);
    void (GL_APIENTRY *gen_buffers)(GLsizei n, GLuint *buffers);
    void (GL_APIENTRY *bind_buffer)(GLenum target, GLuint buffer);
    void (GL_APIENTRY *buffer_data)(GLenum target, GLsizeiptr size, const void *data, GLenum usage);
    void (GL_APIENTRY *delete_buffers)(GLsizei n, const GLuint *buffers);
    void (GL_APIENTRY *enable_attribute)(GLuint index);
    void (GL_APIENTRY *attribute_pointer)(GLuint index, GLint size, GLenum type, GLboolean normalized, GLsizei stride, const void *pointer);
    GLint (GL_APIENTRY *uniform_location)(GLuint program, const GLchar *name);
    void (GL_APIENTRY *uniform_1i)(GLint location, GLint v0);
    void (GL_APIENTRY *uniform_matrix_4fv)(GLint location, GLsizei count, GLboolean transpose, const GLfloat *value);
    void (GL_APIENTRY *active_texture)(GLenum texture);
    void (GL_APIENTRY *blend_equation)(GLenum mode);
    void (GL_APIENTRY *blend_func_separate)(GLenum sfactorRGB, GLenum dfactorRGB, GLenum sfactorAlpha, GLenum dfactorAlpha);
} BongoCatGL;

bool bongo_cat_gl_load(BongoCatGL *gl, BongoCatError *error);
bool bongo_cat_gl_clear_errors(void);
unsigned int bongo_cat_gl_program(BongoCatGL *gl, const char *vertex, const char *fragment,
    BongoCatError *error);

#endif
